#!/bin/bash
# Prometheus TSDB 快照备份：调 admin API 生成快照，打包到 backup/，只保留最近 2 份。
# 由宿主机 cron 每周执行（见 deploy/monitoring/README 里的安装命令）。
set -eu

BASE="${BASE:-/www/java/ecommerce-boot}"
PROM="${PROM:-http://127.0.0.1:19090}"
SNAP_DIR="$BASE/monitoring-data/prometheus/snapshots"
DST="$BASE/backup/prometheus"

# 快照 API 是 admin API 下的 /api/v1/admin/tsdb/snapshot（不是 /-/snapshot）
name=$(curl -sf -X POST "$PROM/api/v1/admin/tsdb/snapshot" | sed -n 's/.*"name":"\([^"]*\)".*/\1/p')
if [ -z "$name" ]; then
  echo "snapshot 创建失败：检查 prometheus 是否带 --web.enable-admin-api" >&2
  exit 1
fi

mkdir -p "$DST"
tar -czf "$DST/prometheus-$name.tar.gz" -C "$SNAP_DIR/$name" .
echo "backup ok: $DST/prometheus-$name.tar.gz ($(du -h "$DST/prometheus-$name.tar.gz" | cut -f1))"

# 只留最近 2 份，避免占满磁盘
ls -1t "$DST"/prometheus-*.tar.gz 2>/dev/null | tail -n +3 | xargs -r rm -f
# 同时清掉已打包的快照目录，Prometheus 的 snapshots 目录不会自动回收
ls -1dt "$SNAP_DIR"/*/ 2>/dev/null | tail -n +3 | xargs -r rm -rf
