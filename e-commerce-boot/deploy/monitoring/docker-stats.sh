#!/bin/bash
# 容器指标采集（cAdvisor 0.49 不兼容 Docker 29 的 overlayfs/containerd 存储，拿不到容器名）。
# 由宿主机 cron 每分钟执行一次，把 docker stats 写成 Prometheus textfile，
# node-exporter 的 textfile collector 读取后随 node-exporter 指标一起暴露。
set -u

OUT_DIR="${1:-/www/java/ecommerce-boot/monitoring-data/textfile}"
mkdir -p "$OUT_DIR"
TMP="$OUT_DIR/docker_stats.prom.tmp"

# 把 "123.4MiB" / "1.2kB" / "0B" 转成字节
to_bytes() {
  awk -v s="$1" 'BEGIN{
    n = 0;
    if (match(s, /^[0-9.]+/)) n = substr(s, RSTART, RLENGTH) + 0;
    if (s ~ /KiB/) n *= 1024;
    else if (s ~ /MiB/) n *= 1048576;
    else if (s ~ /GiB/) n *= 1073741824;
    else if (s ~ /TiB/) n *= 1099511627776;
    else if (s ~ /kB/) n *= 1000;
    else if (s ~ /MB/) n *= 1000000;
    else if (s ~ /GB/) n *= 1000000000;
    printf "%.0f", n;
  }'
}

# 一次 inspect 拿齐所有容器的重启次数 / 运行状态 / 内存上限，避免逐个调用
declare -A LIMIT RESTARTS RUNNING
while IFS='|' read -r cname restarts running mem; do
  cname="${cname#/}"
  [ -z "$cname" ] && continue
  LIMIT["$cname"]="${mem:-0}"
  RESTARTS["$cname"]="${restarts:-0}"
  RUNNING["$cname"]="$running"
done < <(docker ps -aq 2>/dev/null | xargs -r docker inspect \
  --format '{{.Name}}|{{.RestartCount}}|{{.State.Running}}|{{.HostConfig.Memory}}' 2>/dev/null)

{
  echo '# HELP docker_container_cpu_percent 容器 CPU 使用率（docker stats 瞬时值，%）'
  echo '# TYPE docker_container_cpu_percent gauge'
  echo '# HELP docker_container_mem_usage_bytes 容器内存使用量'
  echo '# TYPE docker_container_mem_usage_bytes gauge'
  echo '# HELP docker_container_mem_limit_bytes 容器内存上限（0 表示未限制）'
  echo '# TYPE docker_container_mem_limit_bytes gauge'
  echo '# HELP docker_container_net_receive_bytes_total 容器累计接收字节'
  echo '# TYPE docker_container_net_receive_bytes_total counter'
  echo '# HELP docker_container_net_transmit_bytes_total 容器累计发送字节'
  echo '# TYPE docker_container_net_transmit_bytes_total counter'
  echo '# HELP docker_container_block_read_bytes_total 容器累计磁盘读字节'
  echo '# TYPE docker_container_block_read_bytes_total counter'
  echo '# HELP docker_container_block_write_bytes_total 容器累计磁盘写字节'
  echo '# TYPE docker_container_block_write_bytes_total counter'
  echo '# HELP docker_container_restart_count 容器重启次数'
  echo '# TYPE docker_container_restart_count gauge'
  echo '# HELP docker_container_up 容器是否运行中（1/0）'
  echo '# TYPE docker_container_up gauge'

  # 一次 docker stats 拿全部运行中容器（逐个调用会拖到几分钟）
  timeout 30 docker stats --no-stream --format '{{.Name}}|{{.CPUPerc}}|{{.MemUsage}}|{{.NetIO}}|{{.BlockIO}}' 2>/dev/null \
    | while IFS='|' read -r name cpu mem net blk; do
        [ -z "$name" ] && continue
        cpu="${cpu%%\%}"
        echo "docker_container_cpu_percent{name=\"$name\"} ${cpu:-0}"
        echo "docker_container_mem_usage_bytes{name=\"$name\"} $(to_bytes "${mem%% / *}")"
        echo "docker_container_mem_limit_bytes{name=\"$name\"} ${LIMIT[$name]:-0}"
        echo "docker_container_net_receive_bytes_total{name=\"$name\"} $(to_bytes "${net%% / *}")"
        echo "docker_container_net_transmit_bytes_total{name=\"$name\"} $(to_bytes "${net##* / }")"
        echo "docker_container_block_read_bytes_total{name=\"$name\"} $(to_bytes "${blk%% / *}")"
        echo "docker_container_block_write_bytes_total{name=\"$name\"} $(to_bytes "${blk##* / }")"
      done

  # 所有容器（含已停止）：重启次数与 up
  for cname in "${!RUNNING[@]}"; do
    echo "docker_container_restart_count{name=\"$cname\"} ${RESTARTS[$cname]}"
    if [ "${RUNNING[$cname]}" = "true" ]; then
      echo "docker_container_up{name=\"$cname\"} 1"
    else
      echo "docker_container_up{name=\"$cname\"} 0"
    fi
  done
} > "$TMP" 2>/dev/null

mv -f "$TMP" "$OUT_DIR/docker_stats.prom"
