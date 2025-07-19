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
      Behaviors.withTimers[Command] { timers =>
        // Start periodic health-check timer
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
          ctx.log.info("Periodic health-check tick")
          checkDownAnalysers() // check if any analysers are back up
          Behaviors.same
        
        case AddPacket(packet, replyTo) =>
          val worker           = workers(nextIdx)        // always valid
          val updatedNextIndex = (nextIdx + 1) % workers.size

          // Route the packet to the next worker
          worker ! ProcessPacket(packet)
          println(s"Routing packet ${packet.id} → worker-$nextIdx")
          println(s"Traffic stats: ${GlobalState.stats}")

          // Reply to the sender that the packet was added
          //  no success is guaranteed in the api call to keep it fast
          replyTo ! true

          distributor(workers, updatedNextIndex)

        case GetAnalysers(replyTo) =>
          ctx.log.info("Received request for active analysers")
          replyTo ! AnalysersReply(GlobalState.allAnalysers.toList)
          Behaviors.same

        case AddAnalyser(analyser, replyTo) =>
          ctx.log.info(s"Received analyser: ${analyser.name}")
          GlobalState.register(analyser)
          if (replyTo != null) replyTo ! true
          Behaviors.same
      }
    }
}
