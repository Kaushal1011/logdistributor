package com.kaushal1011

import akka.http.scaladsl.server.Directives.*
import akka.http.scaladsl.model.StatusCodes
import akka.http.scaladsl.server.Route

import scala.concurrent.{ExecutionContextExecutor, Future}
import com.kaushal1011.data._
import akka.actor.typed.ActorRef
import akka.actor.typed.ActorSystem
import akka.actor.typed.scaladsl.AskPattern.*
import akka.util.Timeout

class DistributorRoutes(mainActor: ActorRef[Command])(implicit val system: ActorSystem[_]) {

  import akka.http.scaladsl.marshallers.sprayjson.SprayJsonSupport._
  import JsonFormats._

  private implicit val timeout: Timeout = Timeout.create(system.settings.config.getDuration("my-app.routes.ask-timeout"))
  private implicit val ec: ExecutionContextExecutor = system.executionContext

  // Helper methods to interact with the main actor

  // These methods use the ask pattern to send messages and receive responses
  private def addPacket(pkt: LogPacket): Future[Boolean] =
    mainActor.ask[Boolean](ref => AddPacket(pkt, ref))

  private def addAnalyser(analyser: Analyser): Future[Boolean] =
    mainActor.ask[Boolean](ref => AddAnalyser(analyser, ref))

  private def getAnalysers: Future[List[Analyser]] =
    mainActor.ask[AnalysersReply](ref => GetAnalysers(ref)).map(_.analysers)


  // Define the HTTP routes uses directives and akka's dsl to create the routes
  def distributorRoutes: Route = cors(

  ) {
    concat(
      pathPrefix("health") {
        get {
          complete(StatusCodes.OK -> "True")
        }
      },
      // 🥚 EASTER EGG: Secret hidden endpoint for log distributor lovers
      pathPrefix("🐣") {
        get {
          complete(StatusCodes.OK ->
            """🥚 You found the Easter egg! 🥚
              |
              | Welcome to the secret log distributor Easter egg!
              |
              | Fun facts:
              | • This distributor can handle ~5000 requests/sec
              | • 100 workers are spawned at startup
              | • Weighted round-robin keeps things fair
              | • Even when analysers fail, the show goes on!
              |
              | Now get back to distributing those logs! 📦📋
            """.stripMargin)
        }
      },
      pathPrefix("distributor") {
        concat(
          path("packet") {
            post {
              entity(as[LogPacket]) { packet =>
                onSuccess(addPacket(packet)) {
                  case true => complete(StatusCodes.OK -> "Packet received.")
                  case false => complete(StatusCodes.InternalServerError -> "Packet processing failed.")
                }
              }
            }
          },
          path("analyser") {
            concat(
            post {
              entity(as[Analyser]) { analyser =>
                onSuccess(addAnalyser(analyser)) {
                  case true => complete(StatusCodes.OK -> "Analyser registered.")
                  case false => complete(StatusCodes.InternalServerError -> "Failed to register analyser.")
                }
              }
            },
            get {
              onSuccess(getAnalysers)(analysers => complete(StatusCodes.OK, analysers))
            }
            )

          }
        )
      }
    )
  }
}
