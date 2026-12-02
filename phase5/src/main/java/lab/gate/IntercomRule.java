package lab.gate;
// When an intercom call is allowed to open the door: only a call this terminal placed itself, to the configured
// extension, and only once it is connected. An incoming call can never open it.
final class IntercomRule {
 static boolean mayOpen(boolean enabled,boolean outgoing,boolean connected,String remoteUser,String target){ return enabled&&outgoing&&connected&&target!=null&&!target.isEmpty()&&target.equals(remoteUser); }
}
