// Only public, previously approved records may carry identifying details on product pages.
export const inspectionLabels = {
  NONE: '未提供质检',
  PENDING: '凭证待审',
  VALID: '凭证有效',
  EXPIRED: '凭证已过期',
  REJECTED: '凭证未通过',
  REVOKED: '凭证已撤销',
  PUBLISHED: '当前公示',
  ARCHIVED: '已归档',
}

export const publicReport = inspection => ['VALID', 'EXPIRED'].includes(inspection?.status)
export const canRevoke = row => row?.status === 'PENDING' || row?.published === true
export const changeLabels = {INITIAL:'首次登记',UPDATE:'更新',RENEWAL:'续期',LEGACY:'历史导入'}
export const publication = row => row.published ? '当前公示' : publicReport(row) ? '已归档' : '未公示'
