#!/bin/zsh
# 30 分钟连续运行测试（比赛准入门槛第 3 条）：循环走完整的使用流程，记录内存，检查崩溃 / ANR / 进程重启。
# 用法：tools/soak.sh [分钟=30]
export PICO_HOME="$HOME/Library/PICO/sdk"
P=~/.npm-global/bin/pico-cli; ADB=~/Library/Android/sdk/platform-tools/adb; PKG=com.pinkhighland.manor
MIN=${1:-30}; OUT=~/pinkhighland-pico/tools/shots/soak; mkdir -p $OUT; LOG=$OUT/soak-report.txt; : > $LOG
click() {
  local node=$($P interact query --package $PKG --text "$1" --format json 2>/dev/null | python3 -I -c "
import json,sys; d=json.load(sys.stdin); m=[c for c in d.get('controls',[]) if c.get('name')==sys.argv[1]]; print(m[0]['node']+' '+str(m[0]['actions'][0]['id']) if m else '')" "$1")
  [ -n "$node" ] && $P interact act --package $PKG --node "${node% *}" --action-id "${node#* }" --format json >/dev/null 2>&1
}
mem() { $ADB shell dumpsys meminfo $PKG 2>/dev/null | awk '/TOTAL PSS:/{print $3; exit} /TOTAL:/{print $2; exit}'; }
$P app stop $PKG >/dev/null 2>&1; $ADB logcat -G 16M >/dev/null 2>&1; $ADB logcat -c  # 日志缓冲调大，长时间测试时崩溃记录不会被冲掉
$P app launch $PKG >/dev/null 2>&1; sleep 7
PID0=$($ADB shell pidof $PKG | tr -d '\r'); START=$(date +%s); ROUND=0
echo "开始 $(date '+%H:%M:%S') pid=$PID0 目标 ${MIN} 分钟" | tee -a $LOG
while (( $(date +%s) - START < MIN * 60 )); do
  ROUND=$((ROUND+1))
  click "藏馆手册"; sleep 3; click "可拿在手里的 3D"; sleep 1
  for k in "3D 镀金圣杯" "3D 黄铜机械天文仪"; do click "$k"; sleep 1; click "拿在手里看"; sleep 6; done
  click "复位"; sleep 1; click "放回去"; sleep 2
  click "AI 管家"; sleep 3; click "它在哪一层？"; sleep 2
  click "纪念卡"; sleep 4; click "换一句手记"; sleep 2
  click "走进庄园 · Enter the Manor"; sleep 10
  for z in 大厅 长廊画廊 书房与制表室 工坊 前院; do click "$z"; sleep 7; click "下一处 ›"; sleep 6; done
  click "右转 ↻"; sleep 2; click "↺ 左转"; sleep 2
  click "离开庄园"; sleep 6
  PID=$($ADB shell pidof $PKG | tr -d '\r'); M=$(mem)
  C=$($ADB logcat -d | grep -c -E 'FATAL EXCEPTION|ANR in com.pinkhighland')
  echo "第 $ROUND 轮 $(date '+%H:%M:%S')  pid=$PID  内存PSS=${M}KB  崩溃/ANR=$C" | tee -a $LOG
  if [[ "$PID" != "$PID0" || "$C" != 0 ]]; then echo "✗ 出现崩溃或进程重启" | tee -a $LOG; $ADB logcat -d -b crash > $OUT/crash.txt; break; fi
done
$P capture screenshot --spatial --size 1920x1080 --out $OUT/end.png >/dev/null 2>&1
ELAPSED=$(( ($(date +%s) - START) / 60 ))
echo "结束 $(date '+%H:%M:%S')，连续运行 ${ELAPSED} 分钟，共 $ROUND 轮" | tee -a $LOG
