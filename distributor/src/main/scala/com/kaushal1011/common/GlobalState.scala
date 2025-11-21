package com.kaushal1011.common


import scala.collection.concurrent.TrieMap
import com.kaushal1011.data.Analyser
import java.util.concurrent.ConcurrentHashMap
import org.slf4j.LoggerFactory
/** Global, in-memory registry shared by every actor/JVM thread. */
object GlobalState {
  private val logger = LoggerFactory.getLogger(getClass)

  /** Active analysers keyed by their UUID. */
  /** TrieMap is concurrent datastructure different keys can be modified lockfree concurrently */
  private val analysers: TrieMap[String, Analyser] = TrieMap.empty

  /** Set of active analyser UUIDs. This is used to quickly check if an analyser is active. */
  /** thread safe operations */
  private val activeAnalyserSet = TrieMap.empty[String, Unit]

  /** Messages-sent counter keyed by analyser *name*. */
  private val traffic: TrieMap[String, Long] = TrieMap.empty

  /** Add or replace an analyser definition. */
  /** Add or replace an analyser definition. */
  def register(analyser: Analyser): Unit = {
    logger.info("Registering analyser: {} at {}", analyser.uuid, analyser.url)
    analysers.put(analyser.uuid, analyser)
    activeAnalyserSet.addOne(analyser.uuid, ())
    traffic.put(analyser.uuid, 0L) // Initialize traffic count
    logger.debug("Analyser {} added to active set", analyser.uuid)
  }

  def reregister(analyser: Analyser): Unit = {
    logger.info("Re-registering analyser: {}", analyser.uuid)
    // Ensure it's in the active set
    activeAnalyserSet.addOne(analyser.uuid, ())
    logger.debug("Analyser {} re-registered", analyser.uuid)
  }

  /** Remove analyser from the active pool (e.g. on health-check failure). */
  def deregister(uuid: String): Unit = {
    logger.warn("Deregistering analyser: {}", uuid)
    activeAnalyserSet.remove(uuid)
    logger.debug("Analyser {} removed from active set", uuid)
  }

  /** Increment the traffic counter for the given analyser *name*. */
  def recordTraffic(analyserUuid: String, nMessages: Int): Unit = {
    logger.debug("Recording traffic for analyser {}: {} messages", analyserUuid, nMessages)

    traffic.updateWith(analyserUuid) {
      case Some(count) =>
        val newCount = count + nMessages
        logger.trace("Updated traffic count for {}: {}", analyserUuid, newCount)
        Some(newCount)
      case None =>
        logger.debug("Initializing traffic count for {}: {}", analyserUuid, nMessages)
        Some(nMessages.toLong)
    }
  }

  /** Current snapshot of all active analysers. */
  def allAnalysers: Iterable[Analyser] = {
    val active = analysers.values.filter(a => activeAnalyserSet.contains(a.uuid))
    logger.debug("Fetching all active analysers: {} found", active.size)
    active
  }

  def allBrokenAnalysers: Iterable[Analyser] = {
    val broken = analysers.values.filterNot(a => activeAnalyserSet.contains(a.uuid))
    logger.debug("Fetching all broken analysers: {} found", broken.size)
    broken
  }

  /** Messages sent so far per analyser name. */
  def stats: Map[String, Long] = {
    val result = traffic.toMap.filter((uuid, _) =>
      activeAnalyserSet.contains(uuid)
    )
    logger.debug("Retrieving stats for {} active analysers", result.size)
    result
  }

  def messageSumActiveAnalysers: Long = {
    val sum = traffic.filter { case (uuid, _) =>
      activeAnalyserSet.contains(uuid)
    }.values.sum
    logger.debug("Total messages sent to active analysers: {}", sum)
    sum
  }

}
