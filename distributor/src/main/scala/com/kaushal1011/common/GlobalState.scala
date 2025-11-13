package com.kaushal1011.metrics

import com.kaushal1011.data.LogPacket
import scala.collection.mutable

/**
 * MetricsRegistry provides centralized metrics management for the distributor.
 * It tracks packet and message processing using counters and gauges.
 */
object MetricsRegistry {
  private val packetsTotal = mutable.Map[String, Long]()
  private val messagesTotal = mutable.Map[String, Long]()
  private val messagesByLevel = mutable.Map[String, Long]()

  /**
   * Record a packet being processed
   */
  def recordPacket(packet: LogPacket): Unit = {
    synchronized {
      packetsTotal("total") = packetsTotal.getOrElse("total", 0L) + 1
      messagesTotal("total") = messagesTotal.getOrElse("total", 0L) + packet.messages.length
      
      // Track messages by level
      for (message <- packet.messages) {
        val level = message.level
        messagesByLevel(level) = messagesByLevel.getOrElse(level, 0L) + 1
      }
    }
  }

  /**
   * Get a snapshot of current metrics in Prometheus text format
   */
  def metricsSnapshot(): String = {
    synchronized {
      val sb = new StringBuilder()
      
      // Packets total
      sb.append("# HELP distributor_packets_total Total packets processed by the distributor\n")
      sb.append("# TYPE distributor_packets_total counter\n")
      sb.append(s"distributor_packets_total{app=\"distributor\"} ${packetsTotal.getOrElse(\"total\", 0L)}\n")
      
      // Messages total
      sb.append("# HELP distributor_messages_total Total messages processed by the distributor\n")
      sb.append("# TYPE distributor_messages_total counter\n")
      sb.append(s"distributor_messages_total{app=\"distributor\"} ${messagesTotal.getOrElse(\"total\", 0L)}\n")
      
      // Messages by level
      sb.append("# HELP distributor_messages_by_level_total Messages processed grouped by log level\n")
      sb.append("# TYPE distributor_messages_by_level_total counter\n")
      for ((level, count) <- messagesByLevel) {
        sb.append(s"distributor_messages_by_level_total{app=\"distributor\",level=\"$level\"} $count\n")
      }
      
      sb.toString()
    }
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
