package com.kaushal1011

import akka.actor.typed.{ActorRef, Behavior}
import akka.actor.typed.scaladsl.Behaviors
import com.kaushal1011.data._
import com.kaushal1011.common.{GlobalState, AnalyserUtils}

object DistributorWorker {
  

  /** Stateless-ish behaviour: all shared data lives in GlobalState */
  def apply(): Behavior[Command] = Behaviors.receive { (ctx, msg) =>
    msg match {

      case ProcessPacket(packet) =>
        val analysers = GlobalState.allAnalysers.toSeq
        if (analysers.isEmpty) {
          ctx.log.warn("No analysers registered – dropping packet {}", packet.id)
          Behaviors.same
        } else {
          val target = pickAnalyser(
            packetSize = packet.messages.size,
            analysers  = analysers,
            traffic    = GlobalState.stats
          )

          if (!AnalyserUtils.checkHealthy(target)) {
            GlobalState.deregister(target.uuid)
            ctx.self ! ProcessPacket(packet) // requeue the packet
            Behaviors.same
          }
          else{
            try {
              println(
                s"Routing packet ${packet.id} (${packet.messages.size} msgs) → ${target.name}"
              )
              // send the packet to the target analyser
              AnalyserUtils.sendPacketToAnalyser(
                packet, target
              )(ctx.executionContext)

              // atomically bump the global counter
              GlobalState.recordTraffic(target.uuid, packet.messages.size)

              Behaviors.same
            } catch {
              case ex: Exception =>
                ctx.log.error("Failed to send packet {}: {}", packet.id, ex.getMessage)
                // Drop the packet if sending fails after retry
                Behaviors.same
            }

          }
        }

      case AddAnalyserWorker(analyser) =>
        ctx.log.info("Registering analyser {} (weight {})", analyser.name, analyser.weight)
        GlobalState.register(analyser)
        Behaviors.same

      case RemoveAnalyserWorker(uuid) =>
        ctx.log.info("Deregistering analyser {}", uuid)
        GlobalState.deregister(uuid)
        Behaviors.same
    }
  }

  /**
  * Picks the best analyser based on the current traffic and packet size.
  * The analyser with the least deviation from its expected load is chosen.
  * TODO: sent-expected coult be normalized by the total traffic
  */
  private def pickAnalyser(
                            packetSize: Int,
                            analysers:  Seq[Analyser],
                            traffic:    Map[String, Long]
                          ): Analyser = {
    val totalAfter = traffic.values.sum + packetSize
    val totalWeight = analysers.map(_.weight).sum
    analysers.minBy { a =>
      val sent     = traffic.getOrElse(a.uuid, 0L).toDouble
      val expected = (a.weight / totalWeight) * totalAfter
      (sent - expected)
    }
  }
}
