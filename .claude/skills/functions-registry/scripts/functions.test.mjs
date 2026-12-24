// node --test .claude/skills/functions-registry/scripts/
import test from 'node:test'
import assert from 'node:assert/strict'
import { mkdtemp, mkdir, writeFile, readFile, rm } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { run, validate, renderBlocks, applyBlocks } from './functions.mjs'

const HANDLER_DIR = 'reservations/architecture/src/main/java/com/urbanmove/reservations/adapters/in'

const create = {
  name: 'reservations-create',
  service: 'reservations',
  description: 'Creates a reservation on an available resource.',
  entry: `${HANDLER_DIR}/CreateReservationHandler.java`,
  handler: 'com.urbanmove.reservations.adapters.in.CreateReservationHandler::handleRequest',
  trigger: { type: 'http', method: 'POST', path: '/reservations' },
  auth: ['users'],
  uses: [{ kind: 'dynamodb', name: 'reservations', access: 'readwrite' }],
  publishes: ['VehicleReserved'],
}
const expire = {
  name: 'reservations-expire',
  service: 'reservations',
  description: 'Releases reservations that are not confirmed in time.',
  entry: `${HANDLER_DIR}/ExpireReservationsHandler.java`,
  handler: 'com.urbanmove.reservations.adapters.in.ExpireReservationsHandler::handleRequest',
  trigger: { type: 'schedule', expression: 'rate(1 minute)' },
  publishes: ['ReservationExpired'],
}
const record = {
  name: 'history-record',
  service: 'history',
  description: 'Stores every event in the history.',
  entry: 'history/architecture/src/main/java/com/urbanmove/history/adapters/in/RecordEventHandler.java',
  handler: 'com.urbanmove.history.adapters.in.RecordEventHandler::handleRequest',
  trigger: { type: 'sqs', queue: 'history-events' },
  consumes: ['VehicleReserved', 'ReservationExpired'],
}

async function repo(functions, { extraHandlers = [], readme } = {}) {
  const root = await mkdtemp(join(tmpdir(), 'functions-'))
  await mkdir(join(root, 'applications'), { recursive: true })
  const files = new Set([...functions.map((f) => f.entry), ...extraHandlers])
  for (const file of files) {
    await mkdir(join(root, 'applications', file, '..'), { recursive: true })
    await writeFile(join(root, 'applications', file), 'class X {}')
  }
  await writeFile(join(root, 'applications/functions.json'), JSON.stringify({ functions }))
  if (readme !== undefined) await writeFile(join(root, 'applications/README.md'), readme)
  return root
}

const quiet = async (fn) => {
  const { log, error, warn } = console
  console.log = console.error = console.warn = () => {}
  try { return await fn() } finally { Object.assign(console, { log, error, warn }) }
}

test('a correct registry gives no errors', async () => {
  const root = await repo([create, expire, record])
  const { errors, warnings } = validate({ functions: [create, expire, record] }, { servicesDir: join(root, 'applications') })
  assert.deepEqual(errors, [])
  assert.deepEqual(warnings, [])
  await rm(root, { recursive: true })
})

test('detects duplicates, typos and a handler that does not match entry', async () => {
  const root = await repo([create])
  const broken = [
    create,
    { ...create, name: 'reservations-create' },
    { ...expire, acces: 'x', handler: 'com.urbanmove.reservations.adapters.in.Otra::handleRequest' },
  ]
  const { errors } = validate({ functions: broken }, { servicesDir: join(root, 'applications') })
  const text = errors.join('\n')
  assert.match(text, /duplicate name/)
  assert.match(text, /is already served by/)
  assert.match(text, /unknown field "acces"/)
  assert.match(text, /does not match "entry"/)
  await rm(root, { recursive: true })
})

test('a name that would not fit in AWS with its prefix is an error', async () => {
  const root = await repo([create])
  const named = (length) => validate({ functions: [{ ...create, name: 'reservations-'.padEnd(length, 'x') }] }, { servicesDir: join(root, 'applications') }).errors
  assert.deepEqual(named(32), [])
  assert.match(named(33).join('\n'), /at most 32 characters/)
  await rm(root, { recursive: true })
})

test('requires auth for HTTP, consumes for SQS and a service that matches the module', async () => {
  const root = await repo([create, record])
  const { errors } = validate(
    { functions: [{ ...create, auth: undefined }, { ...record, consumes: undefined }, { ...expire, service: 'rides', name: 'rides-expire' }] },
    { servicesDir: join(root, 'applications') },
  )
  const text = errors.join('\n')
  assert.match(text, /"auth" is required for HTTP/)
  assert.match(text, /needs "consumes"/)
  assert.match(text, /must be in the module "rides\/"/)
  await rm(root, { recursive: true })
})

test('an unregistered handler is an error and an orphan consumer a warning', async () => {
  const root = await repo([create, record], { extraHandlers: [`${HANDLER_DIR}/LooseHandler.java`] })
  const registry = { functions: [create, record] }
  const { errors, warnings } = validate(registry, {
    servicesDir: join(root, 'applications'),
    handlerFiles: [create.entry, record.entry, `${HANDLER_DIR}/LooseHandler.java`],
  })
  assert.equal(errors.length, 1)
  assert.match(errors[0], /unregistered handler: applications\/reservations\/.*LooseHandler/)
  assert.match(warnings.join('\n'), /history-record: consumes ReservationExpired/)
  await rm(root, { recursive: true })
})

test('a planned function does not need its file; if it exists, it warns', async () => {
  const root = await repo([create])
  const planned = { ...expire, status: 'planned' }
  const ok = validate({ functions: [create, planned] }, { servicesDir: join(root, 'applications') })
  assert.deepEqual(ok.errors, [])
  assert.deepEqual(ok.warnings, [])

  const missing = validate({ functions: [create, expire] }, { servicesDir: join(root, 'applications') })
  assert.match(missing.errors.join('\n'), /"entry" does not exist.*"status": "planned"/)

  const stale = validate({ functions: [{ ...create, status: 'planned' }] }, { servicesDir: join(root, 'applications') })
  assert.match(stale.warnings.join('\n'), /already exists; mark it as "implemented"/)

  const wrong = validate({ functions: [{ ...create, status: 'done' }] }, { servicesDir: join(root, 'applications') })
  assert.match(wrong.errors.join('\n'), /"status" must be/)
  await rm(root, { recursive: true })
})

test('the authorizer and sqs/cloudwatch uses are valid; an authorizer does not accept auth', async () => {
  const root = await repo([create])
  const authorizer = { ...expire, name: 'reservations-authorize', status: 'planned', trigger: { type: 'authorizer' }, publishes: undefined,
    uses: [{ kind: 'sqs', name: 'dead-letter-queues', access: 'read' }, { kind: 'cloudwatch', name: 'metrics', access: 'read' }] }
  assert.deepEqual(validate({ functions: [create, authorizer] }, { servicesDir: join(root, 'applications') }).errors, [])
  const bad = validate({ functions: [{ ...authorizer, auth: ['users'] }] }, { servicesDir: join(root, 'applications') })
  assert.match(bad.errors.join('\n'), /"auth" only applies to HTTP functions/)
  assert.match(renderBlocks([authorizer]).triggers, /API Gateway authorizer/)
  await rm(root, { recursive: true })
})

test('renderBlocks matches event producers and consumers', () => {
  const { events, routes, triggers } = renderBlocks([create, expire, record])
  assert.match(events, /\| `ReservationExpired` \| `reservations-expire` \| `history-record` \|/)
  assert.match(routes, /\| POST \| `\/reservations` \| `reservations-create` \| reservations \| users \|/)
  assert.match(triggers, /Scheduled `rate\(1 minute\)`/)
  assert.match(triggers, /SQS `history-events`/)
})

test('sync adds the section, check detects drift and sync is idempotent', async () => {
  const root = await repo([create, expire, record], { readme: '# backend\n\nOwn text.\n' })
  assert.equal(await quiet(() => run('check', root)), 1)

  assert.equal(await quiet(() => run('sync', root)), 0)
  const first = await readFile(join(root, 'applications/README.md'), 'utf8')
  assert.match(first, /Own text\./)
  assert.match(first, /<!-- functions:routes:start -->/)
  assert.equal(await quiet(() => run('check', root)), 0)

  await quiet(() => run('sync', root))
  assert.equal(await readFile(join(root, 'applications/README.md'), 'utf8'), first)

  await writeFile(join(root, 'applications/functions.json'), JSON.stringify({ functions: [create, expire, record, { ...create, name: 'reservations-cancel', entry: `${HANDLER_DIR}/CancelReservationHandler.java`, handler: 'com.urbanmove.reservations.adapters.in.CancelReservationHandler::handleRequest', trigger: { type: 'http', method: 'POST', path: '/reservations/{id}/cancel' } }] }))
  await writeFile(join(root, 'applications', `${HANDLER_DIR}/CancelReservationHandler.java`), 'class X {}')
  assert.equal(await quiet(() => run('check', root)), 1)
  await quiet(() => run('sync', root))
  assert.match(await readFile(join(root, 'applications/README.md'), 'utf8'), /reservations-cancel/)
  await rm(root, { recursive: true })
})

test('sync does not touch the README if the registry is invalid', async () => {
  const root = await repo([create], { readme: '# backend\n' })
  await writeFile(join(root, 'applications/functions.json'), JSON.stringify({ functions: [{ ...create, trigger: { type: 'http', method: 'POST' } }] }))
  assert.equal(await quiet(() => run('sync', root)), 1)
  assert.equal(await readFile(join(root, 'applications/README.md'), 'utf8'), '# backend\n')
  await rm(root, { recursive: true })
})

test('keeps CRLF line endings', () => {
  const out = applyBlocks('# backend\r\n', renderBlocks([]))
  assert.ok(out.includes('\r\n') && !/[^\r]\n/.test(out))
})

test('kinesis, cognito and scheduler triggers are valid; roles are Cognito groups', async () => {
  const root = await repo([create])
  const mk = (name, cls, extra) => ({ name: `reservations-${name}`, service: 'reservations', status: 'planned', description: 'x.',
    entry: `${HANDLER_DIR}/${cls}Handler.java`, handler: `com.urbanmove.reservations.adapters.in.${cls}Handler::handleRequest`, ...extra })
  const rules = mk('rules', 'Rules', { trigger: { type: 'kinesis', stream: 'telemetry' }, consumes: ['TelemetryReported'] })
  const post = mk('post', 'Post', { trigger: { type: 'cognito', event: 'PostConfirmation' }, publishes: ['UserRegistered'] })
  const once = mk('once', 'Once', { trigger: { type: 'scheduler' } })
  const call = mk('call', 'Call', { trigger: { type: 'invoke' }, uses: [{ kind: 'sns', name: 'push', access: 'write' }] })
  assert.deepEqual(validate({ functions: [create, rules, post, once, call] }, { servicesDir: join(root, 'applications') }).errors, [])
  const bad = validate({ functions: [{ ...create, auth: ['maintenance'] }, { ...rules, consumes: undefined }, { ...post, trigger: { type: 'cognito', event: 'Nope' } }] }, { servicesDir: join(root, 'applications') })
  const text = bad.errors.join('\n')
  assert.match(text, /"auth" only accepts/)
  assert.match(text, /kinesis trigger needs "consumes"/)
  assert.match(text, /"trigger.event" must be one of/)
  await rm(root, { recursive: true })
})

test('handlers must live in the adapters.in package (ADR-0007)', () => {
  const outside = { ...create, entry: 'reservations/architecture/src/main/java/com/urbanmove/reservations/CreateReservationHandler.java', handler: 'com.urbanmove.reservations.CreateReservationHandler::handleRequest', status: 'planned' }
  const { errors } = validate({ functions: [outside] }, { servicesDir: '/nonexistent' })
  assert.equal(errors.length, 1)
  assert.match(errors[0], /adapters\.in/)
})
