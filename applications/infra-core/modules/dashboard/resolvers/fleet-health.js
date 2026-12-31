import { util } from '@aws-appsync/utils'

export function request(ctx) {
  return {
    method: 'GET',
    resourcePath: '/analytics/fleet-health',
    params: { headers: { authorization: ctx.request.headers.authorization } },
  }
}

export function response(ctx) {
  if (ctx.error) util.error(ctx.error.message, ctx.error.type)
  if (ctx.result.statusCode !== 200) util.error('The HTTP API refused the query', 'Http' + ctx.result.statusCode)
  const health = JSON.parse(ctx.result.body)
  const byStatus = Object.entries(health.byStatus ?? {}).map(([status, vehicles]) => ({ status, vehicles }))
  return { ...health, byStatus }
}
