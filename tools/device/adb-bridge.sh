#!/system/bin/sh
#
# adb 桥接:让 adbd 在本地 TCP 上监听,proot/Linux 环境里的 adb 客户端就能连上本机。
#
# ## 为什么需要它
#
# 本机的 proot 环境(Arch Linux)只有应用沙箱权限:看不到 /data,也没有 pm/logcat/input。
# adb shell 是 uid 2000,能跑这些命令;要读应用私有数据(正式包)再在 adb shell 里用 su。
# USB adb 只对插着数据线的那台电脑可用,proot 里的 adb 够不着它;没有 WiFi 也用不了
# 「无线调试」,所以只能由 root 把 adbd 直接切成 TCP 模式,走 127.0.0.1。
#
# ## 用法(必须有 root)
#
#     su -c sh /path/to/adb-bridge.sh on      # 开启,adbd 监听 5555
#     su -c sh /path/to/adb-bridge.sh off     # 关闭,恢复 USB-only
#     su -c sh /path/to/adb-bridge.sh status  # 看当前状态
#
# 然后在 proot 环境里:
#
#     adb connect 127.0.0.1:5555
#     adb devices
#
# 首次连接会在手机上弹「允许 USB 调试吗?」,点允许即可(密钥存在 ~/.android/adbkey)。
#
# ## 代价
#
#   - 切到 TCP 后,插着数据线的那台电脑上的 adb 会掉线,直到有人执行 `adb usb`
#     或本脚本的 off。
#   - 5555 监听在所有接口上。没有 WiFi 时实际只有本机可达,但仍建议用完 off。

PORT="${ADB_TCP_PORT:-5555}"

case "${1:-status}" in
  on)
    setprop service.adb.tcp.port "$PORT"
    stop adbd
    start adbd
    echo "adbd 已切到 TCP:监听 $PORT"
    echo "在 proot 里执行: adb connect 127.0.0.1:$PORT"
    ;;
  off)
    setprop service.adb.tcp.port -1
    stop adbd
    start adbd
    echo "adbd 已恢复 USB-only(adb tcpip 端口关闭)"
    ;;
  status)
    echo "service.adb.tcp.port = $(getprop service.adb.tcp.port)"
    echo "adb 端口文件: $(getprop service.adb.tcp.port >/dev/null 2>&1 && cat /dev/null; echo)"
    getprop | grep -E 'adb' | head -10
    ;;
  *)
    echo "用法: $0 on|off|status" >&2
    exit 2
    ;;
esac
