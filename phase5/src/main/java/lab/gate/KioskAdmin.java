package lab.gate;
// Device-administrator component. It only exists so the app can be made device owner, which is what
// Android requires for a real kiosk (lock task mode). It requests no policies.
public final class KioskAdmin extends android.app.admin.DeviceAdminReceiver { }
