// Only public, previously approved records may carry identifying details on product pages.
export const inspectionLabels = {
  NONE: '未提供质检',
  PENDING: '凭证待审',
  VALID: '凭证有效',
  EXPIRED: '凭证已过期',
  REJECTED: '凭证未通过',
  REVOKED: '凭证已作废',
}

export const publicReport = inspection => ['VALID', 'EXPIRED'].includes(inspection?.status)
export const canRevoke = inspection => ['PENDING', 'VALID', 'EXPIRED'].includes(inspection?.status)
