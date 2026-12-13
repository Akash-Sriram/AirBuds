# Keep Android Bluetooth & protocol reflection-free classes intact
-keep class org.airbridge.tws.BudsService$* { *; }
-keep class org.airbridge.tws.RealmeProtocol$* { *; }
-keep class org.airbridge.tws.BudsState { *; }
-keep class org.airbridge.tws.BudsState$* { *; }
