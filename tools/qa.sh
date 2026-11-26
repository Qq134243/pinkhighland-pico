#!/bin/zsh
# 全功能回归测试：按真实用户路径把每个功能点一遍，每步后检查崩溃 / ANR / 加载错误，截图存 tools/shots/qa/
# 用法：tools/qa.sh            （需要模拟器已启动、App 已安装）
export PICO_HOME="$HOME/Library/PICO/sdk"
P=~/.npm-global/bin/pico-cli; ADB=~/Library/Android/sdk/platform-tools/adb; PKG=com.pinkhighland.manor
OUT=~/pinkhighland-pico/tools/shots/qa; mkdir -p $OUT
cd ~/pinkhighland-pico
PASS=0; FAIL=0; LOG=$OUT/qa-report.txt; : > $LOG
say() { echo "$@" | tee -a $LOG; }
# 按「名字完全相同」找按钮，同名的有好几个时点第 N 个（默认第 1 个）；--text 是子串匹配，会和「做成纪念卡」之类撞车
click() {
  local node=$($P interact query --package $PKG --text "$1" --format json 2>/dev/null | python3 -I -c "
import json,sys; d=json.load(sys.stdin); m=[c for c in d.get('controls',[]) if c.get('name')==sys.argv[1]]
i=int(sys.argv[2])-1; print(m[i]['node']+' '+str(m[i]['actions'][0]['id']) if len(m)>i else '')" "$1" "${2:-1}")
  [ -n "$node" ] && $P interact act --package $PKG --node "${node% *}" --action-id "${node#* }" --format json 2>/dev/null | grep -q '"performed":true'
}
shot() { $P capture screenshot --spatial --size 1920x1080 --out $OUT/$1.png >/dev/null 2>&1; }
has() { $P interact query --package $PKG --text "$1" --format json 2>/dev/null | python3 -I -c "import json,sys;d=json.load(sys.stdin);sys.exit(0 if (d.get('controls') or d.get('content')) else 1)"; }
step() { # step <名字> <命令...>
  local name=$1; shift
  if "$@"; then PASS=$((PASS+1)); say "  ✓ $name"; else FAIL=$((FAIL+1)); say "  ✗ $name"; fi
}
crashes() { $ADB logcat -d | grep -c -E 'FATAL EXCEPTION|ANR in com.pinkhighland'; }

$P app stop $PKG >/dev/null 2>&1; $ADB logcat -G 16M >/dev/null 2>&1; $ADB logcat -c  # 日志缓冲调大，长时间测试时崩溃记录不会被冲掉
say "== 启动"
$P app launch $PKG >/dev/null 2>&1; sleep 7
step "大厅窗口显示" has "走进庄园 · Enter the Manor"; shot 01-hall

say "== 参观指南与致谢"
step "打开指南" click "参观指南与致谢"; sleep 4
step "指南内容" has "在庄园里走动"
step "切到致谢" click "素材与致谢"; sleep 1
step "致谢内容" has "背景音乐"; shot 02-guide

say "== 藏馆手册"
step "打开手册" click "藏馆手册"; sleep 4
for f in "一楼" "二楼" "三楼" "可拿在手里的 3D" "全部"; do step "筛选：$f" click "$f"; sleep 1; done
sleep 1; step "选一件作品" click "宝石项链"; sleep 1
step "作品详情" has "333 颗"; shot 03-handbook
step "筛选 3D" click "可拿在手里的 3D"; sleep 1

say "== 拿在手里看（大厅正中）"
for k in "3D 中世纪骑士头盔" "3D 镀金圣杯" "3D 黄铜机械天文仪"; do
  step "选 $k" click "$k"; sleep 1
  step "拿在手里看：$k" click "拿在手里看"; sleep 8
done
step "只有一个 3D 陈列台" sh -c "test \$($P interact query --package $PKG --text 复位 --format json 2>/dev/null | python3 -I -c \"import json,sys;d=json.load(sys.stdin);print(len([c for c in d['controls'] if c['name']=='复位']))\") = 1"
step "停止自转" click "停止自转"; sleep 1
step "复位" click "复位"; sleep 1
shot 04-relics
step "从陈列台问管家" click "问管家" 2; sleep 4
step "管家回答了" has "管家 Reginald"

step "放回去" click "放回去"; sleep 2
step "回到邀请函" has "走进庄园 · Enter the Manor"
say "== AI 管家"
for q in "这件是古董吗？" "该怎么看它？" "它在哪一层？"; do step "问：$q" click "$q"; sleep 2; done
shot 05-butler

say "== 纪念卡"
step "打开纪念卡" click "纪念卡"; sleep 5
step "换一句手记" click "换一句手记"; sleep 2
step "存进相册" click "存进相册"; sleep 3
step "提示已保存" has "已存进相册"
step "相册里有文件" sh -c "$ADB shell ls /sdcard/Pictures/PinkHighland/ 2>/dev/null | grep -q png"
shot 06-keepsake

say "== 管家带路进庄园"
step "带我去那一层" sh -c "true"; for b in 带我去一楼 带我去二楼 带我去三楼; do click "$b" && break; done; sleep 12
step "已进入庄园" has "离开庄园"
shot 07-manor-from-butler

say "== 庄园：每个厅室、每个站点"
typeset -A N; N=(前院 3 大厅 7 螺旋楼梯厅 3 长廊画廊 6 书房与制表室 7 工坊 5)
for z in 前院 大厅 螺旋楼梯厅 长廊画廊 书房与制表室 工坊; do
  step "进入 $z" click "$z"; sleep 9; shot "08-$z-1"
  for ((i=2; i<=${N[$z]}; i++)); do step "  $z 第 $i 处" click "下一处 ›"; sleep 7; done
done
step "左转" click "↺ 左转"; sleep 2
step "右转" click "右转 ↻"; sleep 2
step "关音乐" click "♪ 音乐 开"; sleep 2
step "开音乐" click "♪ 音乐 关"; sleep 2
step "全景都加载成功" sh -c "! $ADB logcat -d | grep -q 'ManorStage: panorama'"
step "器物都加载成功" sh -c "! $ADB logcat -d | grep -q 'ManorStage: load '"
step "音乐加载成功" sh -c "$ADB logcat -d | grep -q 'loadFromAssets success'"
step "离开庄园" click "离开庄园"; sleep 6
step "窗口恢复" has "走进庄园 · Enter the Manor"; shot 09-back

say "== 切到后台再回来（恢复运行）"
PID1=$($ADB shell pidof $PKG | tr -d '\r')
$ADB shell input keyevent KEYCODE_HOME; sleep 4
$P app launch $PKG >/dev/null 2>&1; sleep 6
PID2=$($ADB shell pidof $PKG | tr -d '\r')
step "进程没有被杀（$PID1 → $PID2）" test "$PID1" = "$PID2"
step "回来后大厅可用" has "走进庄园 · Enter the Manor"; shot 10-resume

say "== 退出再启动"
$P app stop $PKG >/dev/null 2>&1; sleep 2
$P app launch $PKG >/dev/null 2>&1; sleep 7
step "重新启动正常" has "走进庄园 · Enter the Manor"

C=$(crashes)
step "全程无崩溃 / 无 ANR（$C）" test "$C" = 0
say "== 结果：通过 $PASS，失败 $FAIL"
