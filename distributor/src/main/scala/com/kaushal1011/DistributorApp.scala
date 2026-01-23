package com.kaushal1011

import akka.actor.typed.{ActorRef, ActorSystem}
import akka.actor.typed.scaladsl.{ActorContext, Behaviors}
import akka.http.scaladsl.Http
import akka.http.scaladsl.server.Route
import com.kaushal1011.data._
import scala.util.{Failure, Success}

object DistributorApp {

  // Starts the HTTP server
  private def startHttpServer(routes: Route)(implicit system: ActorSystem[_]): Unit = {
    import system.executionContext

    val port = sys.env.get("APP_PORT").flatMap(_.toIntOption).getOrElse(8080)
    val futureBinding = Http().newServerAt("0.0.0.0", port).bind(routes)
    futureBinding.onComplete {
      case Success(binding) =>
        val address = binding.localAddress
        system.log.info("Server online at http://{}:{}/", address.getHostString, address.getPort)
      case Failure(ex) =>
        system.log.error("Failed to bind HTTP endpoint, terminating system", ex)
        system.terminate()
    }
  }

  private def spawnWorker(i: Int, context: ActorContext[Nothing] ): ActorRef[Command] = {
    context.spawn(DistributorWorker(), s"DistributorWorker-$i")
  }

  def main(args: Array[String]): Unit = {
    val rootBehavior = Behaviors.setup[Nothing] { context =>

      // 🥚 Easter egg: Hidden startup message
      println("""
        |   ╔════════════════════════════════════════════════════════════╗
        |   ║  🥚  Log Distributor Starting Up  🥚                      ║
        |   ║  Spreading knowledge to the masses... one log at a time!   ║
        |   ║  Psst: Try visiting http://localhost:8080/🐣               ║
        |   ╚════════════════════════════════════════════════════════════╝
      """.stripMargin)

      // Step 1: Spawn distributor workers
      val numWorkers = 100

      val workers = (1 to numWorkers).map { i =>
        spawnWorker(i, context)
      }.toList

      // Step 2: Spawn main distributor actor with worker refs
      val mainActor = context.spawn(DistributorMainActor(workers), "DistributorMainActor")

      // Step 3: Create routes
      val routes = new DistributorRoutes(mainActor)(context.system)

      // Step 4: Start HTTP server
      startHttpServer(routes.distributorRoutes)(context.system)

      Behaviors.empty
    }

    ActorSystem[Nothing](rootBehavior, "DistributorSystem")
  }
}
