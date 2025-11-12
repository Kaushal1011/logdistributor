package com.kaushal1011

import akka.actor.typed.{ActorRef, Behavior}
import akka.actor.typed.scaladsl.Behaviors
import com.kaushal1011.data._
import com.kaushal1011.common.{GlobalState, AnalyserUtils}

object DistributorWorker {
  

  /** Stateless-ish behaviour: all shared data lives in GlobalState */
  def apply(): Behavior[Command] = Behaviors.receive { (ctx, msg) =>
    ctx.log.debug("[DistributorWorker] Received message of type: {}", msg.getClass.getSimpleName)
    msg match {

      case ProcessPacket(packet) =>
        ctx.log.debug("[DistributorWorker] Processing packet {} with {} messages", packet.id, packet.messages.size)
        val analysers = GlobalState.allAnalysers.toSeq
        ctx.log.debug("[DistributorWorker] Current active analysers count: {}", analysers.size)
        if (analysers.isEmpty) {
          ctx.log.warn("No analysers registered – dropping packet {}", packet.id)
          ctx.log.debug("[DistributorWorker] Packet {} dropped due to no available analysers", packet.id)
          Behaviors.same
        } else {
          ctx.log.debug("[DistributorWorker] Selecting best analyser for packet {} from {} candidates", packet.id, analysers.size)
          val target = pickAnalyser(
            packetSize = packet.messages.size,
            analysers  = analysers,
            traffic    = GlobalState.stats
          )
          ctx.log.debug("[DistributorWorker] Selected analyser: {} (UUID: {}, Weight: {})", target.name, target.uuid, target.weight)

          if (!AnalyserUtils.checkHealthy(target)) {
            ctx.log.warn("[DistributorWorker] Selected analyser {} is unhealthy, deregistering and requeuing packet {}", target.name, packet.id)
            GlobalState.deregister(target.uuid)
            ctx.log.debug("[DistributorWorker] Analyser {} deregistered, requeuing packet {}", target.name, packet.id)
            ctx.self ! ProcessPacket(packet) // requeue the packet
            Behaviors.same
          }
          else{
            ctx.log.debug("[DistributorWorker] Analyser {} is healthy, sending packet {}", target.name, packet.id)
            println(
              s"Routing packet ${packet.id} (${packet.messages.size} msgs) → ${target.name}"
            )
            // send the packet to the target analyser
            ctx.log.debug("[DistributorWorker] Sending packet {} to analyser {} at URL: {}", packet.id, target.name, target.url)
            AnalyserUtils.sendPacketToAnalyser(
              packet, target
            )(ctx.executionContext)
            
            // atomically bump the global counter
            ctx.log.debug("[DistributorWorker] Recording traffic for analyser {} - adding {} messages", target.uuid, packet.messages.size)
            GlobalState.recordTraffic(target.uuid, packet.messages.size)
            ctx.log.debug("[DistributorWorker] Traffic recorded successfully for packet {}", packet.id)

            Behaviors.same

          }
        }

      case AddAnalyserWorker(analyser) =>
        ctx.log.debug("[DistributorWorker] Received AddAnalyserWorker message for: {}", analyser.name)
        ctx.log.info("Registering analyser {} (weight {})", analyser.name, analyser.weight)
        ctx.log.debug("[DistributorWorker] Analyser details - UUID: {}, URL: {}", analyser.uuid, analyser.url)
        GlobalState.register(analyser)
        ctx.log.debug("[DistributorWorker] Analyser {} registered successfully", analyser.name)
        Behaviors.same

      case RemoveAnalyserWorker(uuid) =>
        ctx.log.debug("[DistributorWorker] Received RemoveAnalyserWorker message for UUID: {}", uuid)
        ctx.log.info("Deregistering analyser {}", uuid)
        GlobalState.deregister(uuid)
        ctx.log.debug("[DistributorWorker] Analyser {} deregistered successfully", uuid)
        Behaviors.same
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
    val selectedAnalyser = analysers.minBy { a =>
      val sent     = traffic.getOrElse(a.uuid, 0L).toDouble
      val expected = (a.weight / totalWeight) * totalAfter
      val deviation = (sent - expected)
      // Debug: log the calculation for each analyser (can be verbose)
      // println(s"[pickAnalyser] ${a.name}: sent=$sent, expected=$expected, deviation=$deviation")
      deviation
    }
    selectedAnalyser
  }
}
