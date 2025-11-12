package com.kaushal1011

import akka.actor.typed.{ActorRef, Behavior}
import akka.actor.typed.scaladsl.Behaviors
import com.kaushal1011.data._
import com.kaushal1011.common.GlobalState
import com.kaushal1011.common.AnalyserUtils
import scala.concurrent.duration._

object DistributorMainActor {

  private case object Tick extends Command

  private def checkDownAnalysers(): Unit = {
    GlobalState.allBrokenAnalysers.foreach { analyser =>
      if (AnalyserUtils.checkHealthy(analyser)) {
        GlobalState.reregister(analyser)
      }
    }
  }

  def apply(workers: List[ActorRef[Command]]): Behavior[Command] =
    Behaviors.setup[Command] { ctx =>
      ctx.log.debug("[DistributorMainActor] Initializing with {} workers", workers.size)
      Behaviors.withTimers[Command] { timers =>
        // Start periodic health-check timer
        ctx.log.debug("[DistributorMainActor] Starting health-check timer at 3 second intervals")
        timers.startTimerAtFixedRate(Tick, 3.second)
        // Start the distributor behavior for this actor
        distributor(workers, nextIdx = 0)
      }
    }

  private def distributor(
                           workers: List[ActorRef[Command]],
                           nextIdx: Int
                         ): Behavior[Command] =
    Behaviors.receive { (ctx, msg) =>
      msg match {
        case Tick =>
          // Periodic health-check tick
          ctx.log.debug("[DistributorMainActor] Executing periodic health-check tick")
          ctx.log.info("Periodic health-check tick")
          val brokenCount = GlobalState.allBrokenAnalysers.size
          ctx.log.debug("[DistributorMainActor] Found {} broken analysers to check", brokenCount)
          checkDownAnalysers() // check if any analysers are back up
          ctx.log.debug("[DistributorMainActor] Health-check completed")
          Behaviors.same
        
        case AddPacket(packet, replyTo) =>
          ctx.log.debug("[DistributorMainActor] Received AddPacket message for packet {}", packet.id)
          val worker           = workers(nextIdx)        // always valid
          val updatedNextIndex = (nextIdx + 1) % workers.size
          ctx.log.debug("[DistributorMainActor] Current worker index: {}, next index will be: {}", nextIdx, updatedNextIndex)

          // Route the packet to the next worker
          ctx.log.debug("[DistributorMainActor] Routing packet {} to worker at index {}", packet.id, nextIdx)
          worker ! ProcessPacket(packet)
          println(s"Routing packet ${packet.id} → worker-$nextIdx")
          println(s"Traffic stats: ${GlobalState.stats}")

          // Reply to the sender that the packet was added
          //  no success is guaranteed in the api call to keep it fast
          ctx.log.debug("[DistributorMainActor] Sending success reply for packet {}", packet.id)
          replyTo ! true

          distributor(workers, updatedNextIndex)

        case GetAnalysers(replyTo) =>
          ctx.log.debug("[DistributorMainActor] Received GetAnalysers request")
          ctx.log.info("Received request for active analysers")
          val analysersList = GlobalState.allAnalysers.toList
          ctx.log.debug("[DistributorMainActor] Returning {} active analysers", analysersList.size)
          replyTo ! AnalysersReply(analysersList)
          Behaviors.same

        case AddAnalyser(analyser, replyTo) =>
          ctx.log.debug("[DistributorMainActor] Received AddAnalyser message for analyser: {}", analyser.name)
          ctx.log.info(s"Received analyser: ${analyser.name}")
          ctx.log.debug("[DistributorMainActor] Analyser details - UUID: {}, URL: {}, Weight: {}", analyser.uuid, analyser.url, analyser.weight)
          GlobalState.register(analyser)
          ctx.log.debug("[DistributorMainActor] Analyser {} registered successfully", analyser.name)
          if (replyTo != null) {
            ctx.log.debug("[DistributorMainActor] Sending success reply for analyser registration")
            replyTo ! true
          } else {
            ctx.log.warn("[DistributorMainActor] replyTo is null for analyser {}", analyser.name)
          }
          Behaviors.same
      }
    }
}
