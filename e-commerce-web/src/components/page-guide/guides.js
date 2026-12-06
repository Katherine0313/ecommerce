// ==================== 各页面操作指引步骤配置 ====================
// key = 路由 name（顶栏入口和页面自动弹都按 route.name 查这里）。
// 每个步骤：
//   target     : CSS 选择器字符串，或 () => HTMLElement；找不到的步骤会自动跳过，不会卡住
//   title      : 步骤标题
//   description: 步骤说明
//   placement  : 气泡相对目标的位置 top/bottom/left/right（默认 bottom）
//   before     : 进入该步前执行的异步动作（如切换步骤、等待渲染完成）
//
// 定位锚点统一用 data-guide="xxx" 属性，见各页面模板。

const wait = (ms) => new Promise((r) => setTimeout(r, ms))
const fire = (name) => window.dispatchEvent(new CustomEvent(name))
// 引导进入某步前打开对应弹窗：派发事件由页面监听，再等待弹窗渲染
const openModal = (name) => async () => { fire(name); await wait(450) }

// 库存单据类页面的指引模板（入库/出库/调整单结构一致）
const stockGuide = (newAnchor, formWrap, step2) => [
  { target: `[data-guide="${newAnchor}"]`, title: '1. 新建单据', description: '列表可按类型/状态/单号筛选，点「新建」创建单据。', placement: 'bottom' },
  { target: '[data-guide="stk-type"]', title: step2.title, description: step2.desc, placement: 'right', before: openModal(`page-guide:${newAnchor}-open`) },
  { target: '[data-guide="stk-addrow"]', title: '3. 添加明细行', description: '点「+ 添加行」增加一条 SKU 明细。', placement: 'bottom' },
  { target: '[data-guide="stk-table"]', title: '4. 录入 SKU 与数量', description: step2.qtyDesc, placement: 'top' },
  { target: `.${formWrap} .ant-modal-footer .ant-btn-primary`, title: '5. 确定创建', description: '确认明细无误后点「确定」提交，库存即时变动。', placement: 'top' },
]

export const guides = {
  // ============ 添加商品 ============
  addGoods: [
    {
      target: '[data-guide="g-category"]',
      title: '1. 选择商品分类',
      description: '先选商品分类。分类会自动带出规格参数模板，并过滤下方销售规格库，避免看到无关规格。',
      placement: 'right',
    },
    {
      target: '[data-guide="g-name"]',
      title: '2. 填写商品名称',
      description: '填写商品名称（大致即可），后续 AI 文案生成以此为依据，品牌也会按名称自动匹配。',
      placement: 'right',
    },
    {
      target: '[data-guide="g-brand"]',
      title: '3. 选择商品品牌',
      description: '选择品牌；若名称里包含品牌名会自动选中，手动选过后不再覆盖你的选择。',
      placement: 'right',
    },
    {
      target: '[data-guide="g-ai"]',
      title: '4. AI 文案生成',
      description: '可点「AI生成」一键生成名称/副标题/主标题/详情，或单项生成后点「填入」逐项应用；卖点选填，供 AI 参考。',
      placement: 'bottom',
    },
    {
      target: '[data-guide="g-image"]',
      title: '5. 商品主图',
      description: '点「点击上传」传主图，或点「AI 生成主图」让 AI 按商品名自动生成。',
      placement: 'bottom',
    },
    {
      target: '[data-guide="g-detail"]',
      title: '6. 商品详情',
      description: '填写富文本详情，纯文字建议不少于 30 字，便于 AI 与检索读取；可点「AI 详情图」生成详情插图。',
      placement: 'right',
    },
    {
      target: '[data-guide="g-next"]',
      title: '7. 进入下一步',
      description: '基础信息完善后，点「下一步：填写规格」进入规格与销售信息。',
      placement: 'top',
    },
    {
      target: '.specs-editor',
      title: '8. 规格参数',
      description: '选分类后自动带出规格参数模板（参数名只读），也可点「添加参数」手动录入自定义参数。',
      placement: 'bottom',
      before: async () => {
        // 切到第二步：通知 AddGoods 跳过校验直接切换，再等 DOM 渲染
        window.dispatchEvent(new CustomEvent('page-guide:addgoods-goto-step2'))
        await wait(400)
      },
    },
    {
      target: '.sku-editor .spec-picker',
      title: '9. 选择销售规格（SKU）',
      description: '点击规格名标签添加销售规格维度，当前分类的必选规格需全部选中；选中后勾选候选值，自动生成 SKU 表格。',
      placement: 'bottom',
    },
    {
      target: '.sku-editor .batch-bar',
      title: '10. 批量填充价格',
      description: '选好规格后在这里批量填写售价/市场价/成本价，点「应用到全部」一键填充所有 SKU；库存请到「库存管理 → 入库单/调整单」维护。',
      placement: 'bottom',
    },
    {
      target: '[data-guide="g-sales"]',
      title: '11. 销售信息',
      description: '填写商品售价、库存（由 SKU 聚合）、上架状态、商家编码等销售信息。',
      placement: 'top',
    },
    {
      target: '[data-guide="g-submit"]',
      title: '12. 提交商品',
      description: '确认所有信息无误后，点「提交商品」完成上架。',
      placement: 'top',
    },
  ],

  // ============ 销售规格库 ============
  Specs: [
    {
      target: '[data-guide="sp-new-name"]',
      title: '1. 输入规格名',
      description: '在此输入新的规格名，如「颜色」「存储容量」。',
      placement: 'right',
    },
    {
      target: '[data-guide="sp-add-group"]',
      title: '2. 新增规格名',
      description: '点「新增规格名」创建规格组。规格库只维护候选值，商品实际卖哪些值在商品编辑页单独选择。',
      placement: 'bottom',
    },
    {
      target: '.value-input',
      title: '3. 添加候选值',
      description: '在对应规格行内输入候选值（如 曜石黑），回车确认添加；点标签上的 × 可删除候选值。',
      placement: 'top',
    },
    {
      target: '[data-guide="sp-table"]',
      title: '4. 管理规格',
      description: '操作列可重命名、启用/停用、删除规格名；已被商品引用的规格后端会拒绝删除。',
      placement: 'left',
    },
  ],

  // ============ 商品分类 ============
  Categories: [
    {
      target: '.category-table',
      title: '1. 分类列表',
      description: '一级分类行显示「新增分类」，二级分类行显示「关联产品」；每行可编辑、删除、调整排序、开关是否在网店显示。',
      placement: 'top',
    },
    {
      target: '[data-guide="cat-level"]',
      title: '2. 选择分类层级',
      description: '新增分类时先选层级：一级分类展示在商城首页，二级分类挂在一级分类下。',
      placement: 'right',
      before: openModal('page-guide:categories-open-add'),
    },
    {
      target: '[data-guide="cat-name"]',
      title: '3. 填写分类名称',
      description: '填写分类名称，可多语言切换分别录入中/英文名称。',
      placement: 'right',
    },
    {
      target: '[data-guide="cat-spec"]',
      title: '4. 关联规格模板',
      description: '为分类绑定规格模板，新增商品选该分类时会自动生成对应的规格参数行。',
      placement: 'top',
    },
    {
      target: '.drag-modal-addcat .ant-modal-footer .ant-btn-primary',
      title: '5. 保存分类',
      description: '确认信息无误后点「确定」保存分类。',
      placement: 'top',
    },
  ],

  // ============ 优惠券 ============
  Coupon: [
    {
      target: '[data-guide="cp-new"]',
      title: '1. 新建优惠券',
      description: '优惠券列表可按名称/类型/状态筛选；点「新建优惠券」创建。注意：发放方式与券类型创建后不可修改。',
      placement: 'bottom',
    },
    {
      target: '[data-guide="cp-name"]',
      title: '2. 券名称与发放方式',
      description: '填写券名称；发放方式选「普通券」或「秒杀券」，选定后不可更改。',
      placement: 'right',
      before: openModal('page-guide:coupon-open-form'),
    },
    {
      target: '[data-guide="cp-type"]',
      title: '3. 选择券类型',
      description: '券类型选满减券或折扣券；秒杀券会锁定为代金券（固定面额）。',
      placement: 'right',
    },
    {
      target: '[data-guide="cp-scope"]',
      title: '4. 适用商品',
      description: '选择券可用于全场、指定分类或指定商品。',
      placement: 'right',
    },
    {
      target: '[data-guide="cp-total"]',
      title: '5. 发行总量与领取',
      description: '设置发行总量（0 表示不限）、每人限领、领取时间；秒杀券还需设置秒杀价与秒杀时段。',
      placement: 'right',
    },
    {
      target: '[data-guide="cp-valid"]',
      title: '6. 有效期',
      description: '普通券可选固定时段或领取后 N 天内有效；秒杀券有效期跟随秒杀时段。',
      placement: 'right',
    },
    {
      target: '.guide-coupon-form .ant-modal-footer .ant-btn-primary',
      title: '7. 确定创建',
      description: '确认所有规则后点「确定」创建优惠券模板，再到列表「发券」发放给用户。',
      placement: 'top',
    },
  ],

  // ============ 促销活动 ============
  Promotion: [
    {
      target: '[data-guide="pm-new"]',
      title: '1. 新建促销活动',
      description: '活动列表可按类型/状态/名称筛选；点「新建活动」创建，满减活动可被秒杀券配置引用。',
      placement: 'bottom',
    },
    {
      target: '[data-guide="pm-name"]',
      title: '2. 活动名称与类型',
      description: '填写活动名称；促销类型选「直减改价」或「满减改小计」。',
      placement: 'right',
      before: openModal('page-guide:promotion-open-edit'),
    },
    {
      target: '[data-guide="pm-rule"]',
      title: '3. 选择玩法',
      description: '限时折扣/新用户专享/满额减/满额折等玩法决定优惠计算方式。',
      placement: 'right',
    },
    {
      target: '[data-guide="pm-time"]',
      title: '4. 活动时间',
      description: '设置活动起止时间，可勾选用券时间与活动时间一致。',
      placement: 'right',
    },
    {
      target: '[data-guide="pm-product"]',
      title: '5. 选择活动商品',
      description: '直减玩法必选活动商品；满减玩法按订单小计计算，也可限定商品范围。',
      placement: 'top',
    },
    {
      target: '[data-guide="pm-save"]',
      title: '6. 保存活动',
      description: '确认后点「保存」创建活动；保存后可在秒杀券的「满减活动」下拉中引用。',
      placement: 'top',
    },
  ],

  // ============ 库存单据 ============
  StockReceipts: stockGuide('rcpt-new', 'guide-rcpt-form', {
    title: '2. 选择入库类型',
    desc: '选择采购入库/退货入库/其他入库，不同类型便于后续统计。',
    qtyDesc: '在明细行搜索 SKU，填写入库数量，可一次入库多条。',
  }),
  StockShipments: stockGuide('ship-new', 'guide-ship-form', {
    title: '2. 选择出库类型',
    desc: '选手工出库或盘亏出库，订单发货由系统自动生成。',
    qtyDesc: '在明细行搜索 SKU，填写出库数量（不可超过当前库存）。',
  }),
  StockAdjustments: stockGuide('adj-new', 'guide-adj-form', {
    title: '2. 填写备注（选填）',
    desc: '可填写盘点单号等备注信息。',
    qtyDesc: '在明细行搜索 SKU，填写「调整后数量」，差异为 0 的行会被忽略。',
  }),

  // ============ 知识库 ============
  AiKbManage: [
    {
      target: '.head',
      title: '1. 知识库总览',
      description: '按适用范围（客服/运营）、分类、状态、关键词筛选问答条目；客服命中直答，不调用大模型。',
      placement: 'bottom',
    },
    {
      target: '[data-guide="kb-new"]',
      title: '2. 新建条目',
      description: '点「新建条目」单条录入问答；也可用「批量导入」一次导入 Excel。',
      placement: 'bottom',
    },
    {
      target: '[data-guide="kb-question"]',
      title: '3. 填写标准问法',
      description: '填写用户可能问的标准问题，以及匹配关键词（逗号分隔）。',
      placement: 'right',
      before: openModal('page-guide:kb-open-form'),
    },
    {
      target: '[data-guide="kb-answer"]',
      title: '4. 填写答案',
      description: '填写答案原文，命中后直接返回给用户；再设置优先级与启用状态。',
      placement: 'right',
    },
    {
      target: '.guide-kb-form .ant-modal-footer .ant-btn-primary',
      title: '5. 保存条目',
      description: '确认后点「确定」保存，条目立即对命中生效。',
      placement: 'top',
    },
    {
      target: '[data-guide="kb-import"]',
      title: '6. 批量导入',
      description: '先点「下载模板」按格式填写，再点「批量导入」选 .xlsx 预检，确认无误后导入。',
      placement: 'bottom',
      before: async () => { fire('page-guide:kb-close-form'); await wait(400) },
    },
  ],
}
