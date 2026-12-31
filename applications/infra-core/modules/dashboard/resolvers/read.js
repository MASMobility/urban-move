import { util } from '@aws-appsync/utils'

export function request(ctx) {
  return {
    method: 'GET',
    resourcePath: '${path}',
    params: { headers: { authorization: ctx.request.headers.authorization }, query: ctx.args },
  }
}

export function response(ctx) {
  if (ctx.error) util.error(ctx.error.message, ctx.error.type)
  if (ctx.result.statusCode !== 200) util.error('The HTTP API refused the query', 'Http' + ctx.result.statusCode)
  return JSON.parse(ctx.result.body)
}
