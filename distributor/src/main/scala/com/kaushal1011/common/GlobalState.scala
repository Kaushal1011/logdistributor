package com.kaushal1011.common

import com.kaushal1011.data._
import scala.math.max

/**
 * MetricsService provides methods to collect and aggregate metrics from the distributor system.
 * It exposes analyser health status, traffic statistics, worker utilization, and system health.
 */
object MetricsService {

  /**
   * Get metrics for all analysers including health status and traffic statistics.
   */
  def getAnalyserMetrics(): List[AnalyserMetrics] = {
    val allAnalysers = GlobalState.allAnalysers.toList
    val brokenAnalysers = GlobalState.allBrokenAnalysers.toList

    val activeMetrics = allAnalysers.map { analyser =>
      AnalyserMetrics(
        uuid = analyser.uuid,
        name = analyser.name,
        healthy = true,
        packetsReceived = GlobalState.getPacketCount(analyser.uuid),
        messagesReceived = GlobalState.getMessageCount(analyser.uuid),
        weight = analyser.weight
      )
    }

    val inactiveMetrics = brokenAnalysers.map { analyser =>
      AnalyserMetrics(
        uuid = analyser.uuid,
        name = analyser.name,
        healthy = false,
        packetsReceived = GlobalState.getPacketCount(analyser.uuid),
        messagesReceived = GlobalState.getMessageCount(analyser.uuid),
        weight = analyser.weight
      )
    }

    activeMetrics ++ inactiveMetrics
  }

  /**
   * Get system-wide metrics including total packets/messages processed and throughput.
   */
  def getSystemMetrics(): SystemMetrics = {
    val allAnalysers = GlobalState.allAnalysers.toList
    val brokenAnalysers = GlobalState.allBrokenAnalysers.toList
    val totalAnalysers = allAnalysers.size + brokenAnalysers.size
    val healthyCount = allAnalysers.size
    val unhealthyCount = brokenAnalysers.size

    val totalPackets = GlobalState.getTotalPacketsProcessed
    val totalMessages = GlobalState.getTotalMessagesProcessed
    val uptime = GlobalState.getUptime

    // Calculate average packet size
    val avgPacketSize = if (totalPackets > 0) totalMessages.toDouble / totalPackets else 0.0

    // Calculate throughput (packets and messages per second)
    val uptimeSeconds = max(1, uptime / 1000.0) // Avoid division by zero
    val packetsPerSec = totalPackets.toDouble / uptimeSeconds
    val messagesPerSec = totalMessages.toDouble / uptimeSeconds

    SystemMetrics(
      totalAnalysers = totalAnalysers,
      healthyAnalysers = healthyCount,
      unhealthyAnalysers = unhealthyCount,
      totalPacketsProcessed = totalPackets,
      totalMessagesProcessed = totalMessages,
      averagePacketSize = avgPacketSize,
      packetsPerSecond = packetsPerSec,
      messagesPerSecond = messagesPerSec,
      uptime = uptime
    )
  }

  /**
   * Get traffic metrics (message counts) per analyser.
   */
  def getTrafficMetrics(): Map[String, Map[String, Any]] = {
    val allAnalysers = GlobalState.allAnalysers.toList
    val brokenAnalysers = GlobalState.allBrokenAnalysers.toList
    val allAnalysersList = allAnalysers ++ brokenAnalysers

    allAnalysersList.map { analyser =>
      analyser.name -> Map(
        "uuid" -> analyser.uuid,
        "packets" -> GlobalState.getPacketCount(analyser.uuid),
        "messages" -> GlobalState.getMessageCount(analyser.uuid),
        "weight" -> analyser.weight,
        "healthy" -> allAnalysers.contains(analyser)
      )
    }.toMap
  }

  /**
   * Get overall health status including all analysers and system metrics.
   */
  def getHealthStatus(): HealthStatus = {
    val analysers = getAnalyserMetrics()
    val system = getSystemMetrics()
    val status = if (system.healthyAnalysers > 0) "healthy" else "degraded"

    HealthStatus(
      status = status,
      timestamp = System.currentTimeMillis(),
      analysers = analysers,
      system = system
    )
  }

}


package com.kaushal1011.common


import scala.collection.concurrent.TrieMap
import com.kaushal1011.data.Analyser
import java.util.concurrent.ConcurrentHashMap
/** Global, in-memory registry shared by every actor/JVM thread. */
object GlobalState {

  /** Active analysers keyed by their UUID. */
  /** TrieMap is concurrent datastructure different keys can be modified lockfree concurrently */
  private val analysers: TrieMap[String, Analyser] = TrieMap.empty

  /** Set of active analyser UUIDs. This is used to quickly check if an analyser is active. */
  /** thread safe operations */
  private val activeAnalyserSet = TrieMap.empty[String, Unit]

  /** Messages-sent counter keyed by analyser *name*. */
  private val traffic: TrieMap[String, Long] = TrieMap.empty

  /** Add or replace an analyser definition. */
  def register(analyser: Analyser): Unit =
    analysers.put(analyser.uuid, analyser)
    activeAnalyserSet.addOne(analyser.uuid, ())
    traffic.put(analyser.uuid, 0L) // Initialize traffic count

  def reregister(analyser: Analyser): Unit = {
    // Ensure it's in the active set
    activeAnalyserSet.addOne(analyser.uuid, ())
  }

  /** Remove analyser from the active pool (e.g. on health-check failure). */
  def deregister(uuid: String): Unit = {
    activeAnalyserSet.remove(uuid)
  }

  /** Increment the traffic counter for the given analyser *name*. */
  def recordTraffic(analyserUuid: String, nMessages: Int): Unit =


    traffic.updateWith(analyserUuid) {
      case Some(count) => Some(count + nMessages)
      case None        => Some(nMessages.toLong)

    }

  /** Current snapshot of all active analysers. */
  def allAnalysers: Iterable[Analyser] =
    analysers.values.filter(a => activeAnalyserSet.contains(a.uuid))

  def allBrokenAnalysers: Iterable[Analyser] =
    analysers.values.filterNot(a => activeAnalyserSet.contains(a.uuid))

  /** Messages sent so far per analyser name. */
  def stats: Map[String, Long] =
    traffic.toMap.filter((uuid, _) =>
      activeAnalyserSet.contains(uuid)
    )

  def messageSumActiveAnalysers: Long = {
    traffic.filter { case (uuid, _) =>
      activeAnalyserSet.contains(uuid)
    }.values.sum
  }

}
