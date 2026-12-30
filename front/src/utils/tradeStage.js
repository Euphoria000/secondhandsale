export const stageLabel = {
  WAIT_PAYMENT: '待付款', WAIT_SHIP: '待发货', SHIPPED: '已发货', SIGNED: '已签收',
  RETENTION: '分期结算中', COMPLETED: '已结清', CANCELLED: '已取消', REFUNDED: '已退款',
}

export const isTrade = row => row?.tradeType === 0 && Object.hasOwn(stageLabel, row?.tradeStage)
export const orderKind = row => row?.tradeType === 1 ? '历史换物' : isTrade(row) ? '普通购买' : '历史购买'
export const orderStatus = row => isTrade(row) ? stageLabel[row.tradeStage] : '已归档'
export const orderTag = row => {
  if (!isTrade(row)) return 'info'
  return { WAIT_PAYMENT:'warning', COMPLETED:'success', REFUNDED:'info', CANCELLED:'info' }[row.tradeStage] || 'primary'
}
export const goodsStatus = { 0:'在售', 1:'已售出', 2:'已下架', 3:'历史锁定', 4:'交易中' }
export const money = value => value == null ? '—' : `¥${Number(value).toFixed(2)}`
