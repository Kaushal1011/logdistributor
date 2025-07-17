package com.kaushal1011

//#json-formats
import spray.json.RootJsonFormat
import spray.json.DefaultJsonProtocol
import com.kaushal1011.data._

object JsonFormats {
  import DefaultJsonProtocol._

  
  implicit val logMessageFormat: RootJsonFormat[LogMessage] = jsonFormat2(LogMessage.apply)
  implicit val logPacketFormat: RootJsonFormat[LogPacket] = jsonFormat3(LogPacket.apply)
  implicit val analyserFormat: RootJsonFormat[Analyser] = jsonFormat4(Analyser.apply)
  implicit val analyserListFormat: RootJsonFormat[List[Analyser]] = listFormat[Analyser]
  
  
}
//#json-formats
