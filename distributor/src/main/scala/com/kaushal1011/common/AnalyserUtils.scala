package com.kaushal1011.common

import com.kaushal1011.data._
import com.kaushal1011.JsonFormats._
import spray.json._
import org.slf4j.LoggerFactory

import java.net.URI
import java.net.http.{HttpClient, HttpRequest, HttpResponse}
import java.time.Duration
import java.util.concurrent.CompletableFuture
import scala.concurrent.ExecutionContext

object AnalyserUtils {
  private val logger = LoggerFactory.getLogger(getClass)

  /* ───────── shared client ───────── */
  private val Timeout = Duration.ofMillis(500)

  private val client: HttpClient =
    HttpClient.newBuilder()
      .version(HttpClient.Version.HTTP_1_1)
      .connectTimeout(Timeout)
      .build()

  def checkHealthy(a: Analyser): Boolean = {
    logger.debug("Checking health of analyser: {} at {}", a.uuid, a.url)
    val req = HttpRequest.newBuilder()
      .uri(URI.create(s"${a.url}/heartbeat"))
      .timeout(Timeout)
      .GET()
      .build()

    try {
      val resp = client.send(req, HttpResponse.BodyHandlers.ofString())
      val isHealthy = resp.statusCode() == 200 && {
        val js = resp.body().parseJson.asJsObject
        js.fields.get("alive").contains(JsBoolean(true))
      }
      if (isHealthy) {
        logger.info("Analyser {} is healthy", a.uuid)
      } else {
        logger.warn("Analyser {} health check failed (status: {})", a.uuid, resp.statusCode())
      }
      isHealthy
    } catch {
      case ex: Throwable =>
        logger.error("Health check failed for analyser {}: {}", a.uuid, ex.getMessage)
        false
    }
  }

  /* ───────── fire‑and‑forget POST ───────── */
  def sendPacketToAnalyser(pkt: LogPacket, a: Analyser)
                          (implicit ec: ExecutionContext): Unit = {
    logger.debug("Sending packet {} to analyser {} at {}", pkt.id, a.uuid, a.url)
    val json = pkt.toJson.compactPrint

    val req = HttpRequest.newBuilder()
      .uri(URI.create(s"${a.url}/analyse"))
      .timeout(Timeout)
      .header("Content-Type", "application/json")
      .POST(HttpRequest.BodyPublishers.ofString(json))
      .build()

    // launch and immediately discard the future so caller returns at once
    client.sendAsync(req, HttpResponse.BodyHandlers.discarding())
      .exceptionally { ex =>
        logger.error("Failed to send packet {} to analyser {}: {}", pkt.id, a.uuid, ex.getMessage)
        null
      }
    logger.trace("Packet {} sent asynchronously to analyser {}", pkt.id, a.uuid)
    ()
  }
}
}
