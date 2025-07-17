package com.kaushal1011.data

case class LogMessage(
                       level: String,
                       message: String
                     )

case class LogPacket(
                      id: String,
                      timestamp: Long,
                      messages: List[LogMessage]
                    )

case class Analyser(
                     uuid: String,
                     name: String,
                     url: String,
                     weight: Double,
                   )


trait Command


case class GetAnalysers(
                         replyTo:  akka.actor.typed.ActorRef[AnalysersReply]
                       ) extends Command

case class AnalysersReply(
                         analysers: List[Analyser]
                       ) extends Command

case class AddPacket(
                     packet: LogPacket,
                     replyTo: akka.actor.typed.ActorRef[Boolean]
                   ) extends Command

case class AddAnalyser(
                        analyser: Analyser,
                        replyTo: akka.actor.typed.ActorRef[Boolean]
                      ) extends Command

case class AddAnalyserWorker(
                              analyser: Analyser
                            ) extends Command

case class RemoveAnalyserWorker(
                               uuid: String
                               ) extends Command

case class ProcessPacket(
                        packet: LogPacket
                      ) extends Command