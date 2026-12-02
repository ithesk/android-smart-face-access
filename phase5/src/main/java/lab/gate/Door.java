package lab.gate;
// The only place a door command can leave the app. There is NO physical controller yet (the ESP32 comes in a later
// phase): the one implementation records the request and opens nothing.
interface Door { void open(String via);
 final class Simulated implements Door { private final Main a; Simulated(Main a){ this.a=a; }
  public void open(String via){ a.doorSimulated(via); } }
}
