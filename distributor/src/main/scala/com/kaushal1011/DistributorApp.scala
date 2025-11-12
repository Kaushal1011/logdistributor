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
    system.log.debug("[DistributorApp] Starting HTTP server on port {}", port)
    val futureBinding = Http().newServerAt("0.0.0.0", port).bind(routes)
    futureBinding.onComplete {
      case Success(binding) =>
        val address = binding.localAddress
        system.log.debug("[DistributorApp] HTTP server binding successful")
        system.log.info("Server online at http://{}:{}/", address.getHostString, address.getPort)
      case Failure(ex) =>
        system.log.error("[DistributorApp] Failed to bind HTTP endpoint, terminating system", ex)
        system.log.error("Failed to bind HTTP endpoint, terminating system", ex)
        system.terminate()
    }
  }

  private def spawnWorker(i: Int, context: ActorContext[Nothing] ): ActorRef[Command] = {
    context.log.debug("[DistributorApp] Spawning DistributorWorker-{}", i)
    context.spawn(DistributorWorker(), s"DistributorWorker-$i")
  }

  def main(args: Array[String]): Unit = {
    val rootBehavior = Behaviors.setup[Nothing] { context =>
      context.log.debug("[DistributorApp] Initializing DistributorSystem")

      // Step 1: Spawn distributor workers
      val numWorkers = 100
      context.log.debug("[DistributorApp] Spawning {} distributor workers", numWorkers)

      val workers = (1 to numWorkers).map { i =>
        spawnWorker(i, context)
      }.toList
      context.log.debug("[DistributorApp] All {} workers spawned successfully", workers.size)

      // Step 2: Spawn main distributor actor with worker refs
      context.log.debug("[DistributorApp] Spawning DistributorMainActor")
      val mainActor = context.spawn(DistributorMainActor(workers), "DistributorMainActor")
      context.log.debug("[DistributorApp] DistributorMainActor spawned successfully")

      // Step 3: Create routes
      context.log.debug("[DistributorApp] Creating HTTP routes")
      val routes = new DistributorRoutes(mainActor)(context.system)
      context.log.debug("[DistributorApp] HTTP routes created successfully")

      // Step 4: Start HTTP server
      context.log.debug("[DistributorApp] Starting HTTP server")
      startHttpServer(routes.distributorRoutes)(context.system)

      context.log.debug("[DistributorApp] DistributorSystem initialization complete")
      Behaviors.empty
    }

    ActorSystem[Nothing](rootBehavior, "DistributorSystem")
  }
