# Alertmanager 邮件告警模板。
# 占位符 __SMTP_FROM__ / __SMTP_TO__ / __SMTP_PASSWORD__ 由 docker-compose.yml 的
# entrypoint 在容器启动时用 .env 里的同名变量渲染（Alertmanager 不支持 --config.expand-env），
# 渲染后写到容器内 /tmp/alertmanager.yml 再启动主进程，仓库里不出现真实授权码。
#
# QQ 邮箱注意：
# - 先用 smtp.qq.com:587 + STARTTLS（Alertmanager 不支持 465 隐式 TLS）
# - smtp_auth_password 填「授权码」，不是 QQ 登录密码
# - smtp_from 必须与 smtp_auth_username 一致，否则 QQ 拒绝投递
global:
  resolve_timeout: 5m
  smtp_smarthost: "smtp.qq.com:587"
  smtp_from: "__SMTP_FROM__"
  smtp_auth_username: "__SMTP_FROM__"
  smtp_auth_password: "__SMTP_PASSWORD__"
  smtp_require_tls: true

route:
  receiver: email-warning
  group_by: [alertname, service, name]
  group_wait: 30s
  group_interval: 5m
  repeat_interval: 4h
  routes:
    # critical 立即发、1 小时重发；warning 4 小时重发
    - matchers: ['severity="critical"']
      receiver: email-critical
      repeat_interval: 1h
    - matchers: ['severity="warning"']
      receiver: email-warning

inhibit_rules:
  # 抓取都失败了，就没必要再报这个实例的 JVM / P99 派生告警
  - source_matchers: ['alertname="ServiceDown"']
    target_matchers: ['severity=~"warning|info"']
    equal: [instance]

receivers:
  - name: email-critical
    email_configs: &email_cfg
      - to: "__SMTP_TO__"
        send_resolved: true
        headers:
          Subject: '[{{ .Status | toUpper }}][{{ .CommonLabels.severity }}] {{ .GroupLabels.alertname }} ({{ .Alerts | len }})'
        text: |
          {{ range .Alerts }}【{{ .Status | toUpper }}】{{ .Labels.alertname }}
          级别: {{ .Labels.severity }}
          实例: {{ .Labels.instance }}
          摘要: {{ .Annotations.summary }}
          详情: {{ .Annotations.description }}
          {{ end }}
          查看: http://127.0.0.1:19093（经 SSH 隧道 ssh -L 19093:127.0.0.1:19093）

  - name: email-warning
    email_configs: *email_cfg

