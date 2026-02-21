#!/bin/sh
# Chạy client game (NROLOCAL.exe) trên Linux bằng Wine.
# Cài Wine 64-bit: sudo apt install wine64
# (NROLOCAL.exe là app 64-bit, cần prefix 64-bit)
cd "$(dirname "$0")"
if ! command -v wine >/dev/null 2>&1; then
    echo "Cần cài Wine: sudo apt install wine64"
    exit 1
fi
# Dùng prefix 64-bit (tránh lỗi "64-bit application not supported in 32-bit prefix")
export WINEARCH=win64
# Giảm nhấp nháy: bật VSync. Nếu vẫn nhấp nháy: thử chạy trong virtual desktop — đổi dòng exec cuối thành:
#   exec wine explorer /desktop=Game,1280x720 NROLOCAL.exe
# Hoặc trên Ubuntu/GNOME: tắt compositor khi chơi (Settings → Disable "Unredirect fullscreen windows" hoặc dùng extension).
export __GL_SYNC_TO_VBLANK=1
# Bật bộ gõ (tiếng Việt/Unicode): bỏ comment 1 trong 2 dòng dưới (ibus hoặc fcitx)
# export GTK_IM_MODULE=ibus QT_IM_MODULE=ibus
# export GTK_IM_MODULE=fcitx QT_IM_MODULE=fcitx XMODIFIERS=@im=fcitx
# Tắt log Wine (bỏ comment dòng dưới nếu cần debug)
export WINEDEBUG=-all
exec wine NROLOCAL.exe
