#!/system/bin/sh
# Charge limit for the face terminal (Redmi A5, Unisoc charger-manager). Runs as root, outside the app.
# Install: copy to /data/adb/service.d/charge-limit.sh (chmod 755). Remove: delete that file, then
#   echo 0 > /sys/class/power_supply/battery/charger.0/stop_charge   (or just reboot).
# It reads four numbers the app writes and never executes anything from that file.
# Same rule as lab.gate.ChargeRule: stop at `high`, resume at `low`, stop on heat, and fall back to
# normal charging whenever something is missing or out of range.
PKG=${1:-lab.gate}
P=${CL_SYS:-/sys/class/power_supply}; NODE=$P/battery/charger.0/stop_charge; D=${CL_DIR:-/data/data/$PKG/files}   # CL_* only for the simulation in tests
[ -w "$NODE" ] || exit 0
num(){ sed -n "s/^$1=\([0-9]\{1,3\}\)\$/\1/p" "$D/charge.conf" 2>/dev/null | head -n 1; }
stopped=${CL_STOPPED:-0}; [ -n "$CL_ONCE" ] || echo 0 > $NODE
trap 'echo 0 > $NODE; exit 0' TERM INT
while true; do
  on=$(num on); low=$(num low); high=$(num high); maxt=$(num maxtemp); reason=ok
  case "$on$low$high$maxt" in *[!0-9]*|"") on=0;; esac
  [ -n "$low" ] && [ -n "$high" ] && [ -n "$maxt" ] || on=0
  if [ "$on" = 1 ]; then
    if [ "$low" -lt 20 ] || [ "$low" -gt 90 ] || [ "$high" -gt 100 ] || [ "$high" -lt $((low+3)) ] || [ "$maxt" -lt 35 ] || [ "$maxt" -gt 50 ]; then on=0; reason=limites_no_validos; fi
  fi
  level=$(cat $P/battery/capacity 2>/dev/null); temp=$(cat $P/battery/temp 2>/dev/null); cur=$(cat $P/battery/current_now 2>/dev/null)
  plugged=0; [ "$(cat $P/usb/online 2>/dev/null)" = 1 ] && plugged=1; [ "$(cat $P/ac/online 2>/dev/null)" = 1 ] && plugged=1
  case "$level" in ''|*[!0-9]*) level=-1;; esac; case "$temp" in ''|*[!0-9-]*) temp=0;; esac
  want=$stopped
  if [ "$on" != 1 ] || [ "$plugged" != 1 ] || [ "$level" -lt 0 ]; then want=0; [ "$on" != 1 ] && [ "$reason" = ok ] && reason=desactivado; [ "$on" = 1 ] && [ "$plugged" != 1 ] && reason=sin_alimentacion
  elif [ "$temp" -ge $((maxt*10)) ]; then want=1; reason=temperatura
  elif [ "$stopped" = 1 ] && [ "$temp" -gt $(((maxt-3)*10)) ] && [ "$level" -gt "$low" ]; then want=1; reason=enfriando
  elif [ "$level" -ge "$high" ]; then want=1; reason=limite_alcanzado
  elif [ "$level" -le "$low" ]; then if [ "$stopped" = 1 ] && [ "$temp" -gt $(((maxt-3)*10)) ]; then want=1; reason=enfriando; else want=0; reason=cargando; fi
  else [ "$stopped" = 1 ] && reason=en_reposo || reason=cargando; fi
  if [ "$want" != "$stopped" ]; then echo $want > $NODE && stopped=$want; fi
  if [ -d "$D" ]; then
    printf 'ts=%s\nlevel=%s\ntemp=%s\nplugged=%s\nstopped=%s\ncurrent_ua=%s\nreason=%s\non=%s\n' "$(date +%s)" "$level" "$temp" "$plugged" "$stopped" "$cur" "$reason" "$on" > "$D/charge.status.tmp"
    chown "$(stat -c %u:%g "$D" 2>/dev/null)" "$D/charge.status.tmp" 2>/dev/null; chmod 600 "$D/charge.status.tmp"; chcon "$(ls -Zd "$D" | cut -d' ' -f1)" "$D/charge.status.tmp" 2>/dev/null
    mv -f "$D/charge.status.tmp" "$D/charge.status"
  fi
  [ -n "$CL_ONCE" ] && exit 0
  sleep 60 & wait $!
done
