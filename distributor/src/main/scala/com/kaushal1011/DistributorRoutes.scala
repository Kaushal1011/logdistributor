package com.kaushal1011

import akka.http.scaladsl.server.Directives.*
import akka.http.scaladsl.model.StatusCodes
import akka.http.scaladsl.server.Route
import org.slf4j.LoggerFactory

import scala.concurrent.{ExecutionContextExecutor, Future}
import com.kaushal1011.data._
import akka.actor.typed.ActorRef
import akka.actor.typed.ActorSystem
import akka.actor.typed.scaladsl.AskPattern.*
import akka.util.Timeout

class DistributorRoutes(mainActor: ActorRef[Command])(implicit val system: ActorSystem[_]) {

  private val logger = LoggerFactory.getLogger(getClass)

  import akka.http.scaladsl.marshallers.sprayjson.SprayJsonSupport._
  import JsonFormats._

  private implicit val timeout: Timeout = Timeout.create(system.settings.config.getDuration("my-app.routes.ask-timeout"))
  private implicit val ec: ExecutionContextExecutor = system.executionContext

  // Helper methods to interact with the main actor

  // These methods use the ask pattern to send messages and receive responses
  private def addPacket(pkt: LogPacket): Future[Boolean] = {
    logger.debug("Adding packet: {}", pkt.id)
    mainActor.ask[Boolean](ref => AddPacket(pkt, ref))
  }

  private def addAnalyser(analyser: Analyser): Future[Boolean] = {
    logger.info("Registering analyser: {} at {}", analyser.uuid, analyser.url)
    mainActor.ask[Boolean](ref => AddAnalyser(analyser, ref))
  }

  private def getAnalysers: Future[List[Analyser]] = {
    logger.debug("Fetching list of analysers")
    mainActor.ask[AnalysersReply](ref => GetAnalysers(ref)).map(_.analysers)
  }


  // Define the HTTP routes uses directives and akka's dsl to create the routes
  def distributorRoutes: Route = cors(

  ) {
    concat(
      pathPrefix("health") {
        get {
          complete(StatusCodes.OK -> "True")
        }
      },
      pathPrefix("distributor") {
        concat(
          path("packet") {
            post {
              entity(as[LogPacket]) { packet =>
                logger.debug("Received packet on /distributor/packet endpoint")
                onSuccess(addPacket(packet)) {
                  case true =>
                    logger.info("Packet processed successfully")
                    complete(StatusCodes.OK -> "Packet received.")
                  case false =>
                    logger.error("Packet processing failed")
                    complete(StatusCodes.InternalServerError -> "Packet processing failed.")
                }
              }
            }
          },
          path("analyser") {
            concat(
            post {
              entity(as[Analyser]) { analyser =>
                logger.debug("Received analyser registration request: {}", analyser.uuid)
                onSuccess(addAnalyser(analyser)) {
                  case true =>
                    logger.info("Analyser registered successfully: {}", analyser.uuid)
                    complete(StatusCodes.OK -> "Analyser registered.")
                  case false =>
                    logger.error("Failed to register analyser: {}", analyser.uuid)
                    complete(StatusCodes.InternalServerError -> "Failed to register analyser.")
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
