#!/bin/bash
# 가상 휴대폰 시험: 뒤로 단추 → 종료 창 → [예] 한 번에 꺼지는지, 뒤로 두 번에 꺼지는지
P=kr.chosh.yesucar; mkdir -p shots; bad=0
shot(){ adb exec-out screencap -p > shots/$1.png; }
isup(){ adb shell dumpsys activity activities | grep -E "topResumedActivity|mResumedActivity" | grep -q $P; }
# 종료 창이 나올 때까지 뒤로 (등록 창이 떠 있으면 첫 번째는 그 창을 닫음)
# 등록 창 닫힌 화면도 찍음
ask(){ for i in 1 2 3; do adb shell input keyevent BACK; sleep 2
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml shots/u.xml >/dev/null 2>&1
  shot 1b-back$i; grep -q "종료하시겠습니까" shots/u.xml && { echo "종료 창: 뒤로 $i 번째"; return 0; }; done; echo "종료 창이 안 나옴"; bad=1; return 1; }
open(){ adb shell am start -W -n $P/.MainActivity; sleep $1; }
adb install -r test.apk
for i in $(seq 1 30); do adb shell ping -c1 -W2 chosh3844-art.github.io 2>/dev/null | grep -q "1 received" && { echo "인터넷 준비됨"; break; }; sleep 3; done
open 45; shot 1-open; isup && echo "열림 확인" || { echo "열리지 않음"; bad=1; }
ask; shot 2-dialog
adb shell input keyevent BACK; sleep 2; shot 3-back-twice
isup && { echo "종료 창에서 뒤로: 안 꺼짐"; bad=1; } || echo "종료 창에서 뒤로: 꺼짐 확인"
open 25; ask
XY=$(python3 - shots/u.xml <<'PY'
import re,sys
s=open(sys.argv[1],encoding='utf8').read()
m=re.search(r'text="예"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s)
print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2) if m else print('')
PY
)
echo "[예] 자리: $XY"; [ -z "$XY" ] && { echo "[예] 단추를 못 찾음"; bad=1; }
adb shell input tap $XY; sleep 2; shot 4-yes
isup && { echo "[예] 한 번: 안 꺼짐"; bad=1; } || echo "[예] 한 번: 꺼짐 확인"
# 인터넷이 없을 때 안내 화면
adb shell svc wifi disable; adb shell svc data disable; sleep 4; adb shell am force-stop $P; adb shell pm clear $P; open 8; shot 5-offline
adb shell svc wifi enable; adb shell svc data enable; sleep 40; shot 6-online-again
adb logcat -d | grep -E "AndroidRuntime|FATAL" | head
exit $bad
