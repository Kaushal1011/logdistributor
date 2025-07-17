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
//    println(s"Recording traffic for analyser $analyserUuid: $nMessages messages")

    traffic.updateWith(analyserUuid) {
      case Some(count) => Some(count + nMessages)
      case None        => Some(nMessages.toLong)

    }

//    println(s"Updated traffic for analyser $analyserUuid: ${traffic(analyserUuid)} messages")

  // ───────────────────────────────────────────
  //  Read-only accessors
  // ───────────────────────────────────────────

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
