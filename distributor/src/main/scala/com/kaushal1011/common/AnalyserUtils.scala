package com.kaushal1011.common

import com.kaushal1011.data._
import com.kaushal1011.JsonFormats._
import spray.json._

import java.net.URI
import java.net.http.{HttpClient, HttpRequest, HttpResponse}
import java.time.Duration
import java.util.concurrent.CompletableFuture
import scala.concurrent.ExecutionContext

object AnalyserUtils {

  /* ───────── shared client with connection pooling ───────── */
  private val Timeout = Duration.ofMillis(500)

  private val client: HttpClient =
    HttpClient.newBuilder()
      .version(HttpClient.Version.HTTP_2)
      .connectTimeout(Timeout)
      .executor {
        // Use virtual threads for better concurrency (Java 19+)
        // or fallback to default executor if unavailable
        try {
          val threadClass = Class.forName("java.lang.Thread")
          val ofVirtualMethod = threadClass.getMethod("ofVirtual")
          val builder = ofVirtualMethod.invoke(null)
          val builderClass = builder.getClass
          val factoryMethod = builderClass.getMethod("factory")
          factoryMethod.invoke(builder).asInstanceOf[java.util.concurrent.ThreadFactory]
        } catch {
          case _: Throwable => null // fallback to default
        }
      }
      .build()

  def checkHealthy(a: Analyser): Boolean = {
    val req = HttpRequest.newBuilder()
      .uri(URI.create(s"${a.url}/heartbeat"))
      .timeout(Timeout)
      .GET()
      .build()

    try {
      val resp = client.send(req, HttpResponse.BodyHandlers.ofString())
      resp.statusCode() == 200 && {
        val js = resp.body().parseJson.asJsObject
        js.fields.get("alive").contains(JsBoolean(true))
      }
    } catch { case _: Throwable => false }
  }

  /* ───────── fire‑and‑forget POST ───────── */
  def sendPacketToAnalyser(pkt: LogPacket, a: Analyser)
                          (implicit ec: ExecutionContext): Unit = {
    val json = pkt.toJson.compactPrint

    val req = HttpRequest.newBuilder()
      .uri(URI.create(s"${a.url}/analyse"))
      .timeout(Timeout)
      .header("Content-Type", "application/json")
      .POST(HttpRequest.BodyPublishers.ofString(json))
      .build()

    // launch and immediately discard the future so caller returns at once
    client.sendAsync(req, HttpResponse.BodyHandlers.discarding())
      .exceptionally(_ => null)
    ()
  }
}
