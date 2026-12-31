// node --test .claude/skills/functions-registry/scripts/
import test from 'node:test'
import assert from 'node:assert/strict'
import { mkdtemp, mkdir, writeFile, readFile, rm } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { run, validate, renderBlocks, applyBlocks } from './functions.mjs'

const HANDLER_DIR = 'services/reservations/architecture/src/main/java/com/urbanmove/reservations/adapters/in'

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
  entry: 'services/history/architecture/src/main/java/com/urbanmove/history/adapters/in/RecordEventHandler.java',
  handler: 'com.urbanmove.history.adapters.in.RecordEventHandler::handleRequest',
  trigger: { type: 'sqs', queue: 'history-events' },
  consumes: ['VehicleReserved', 'ReservationExpired'],
}

async function repo(functions, { extraHandlers = [], readme } = {}) {
  const root = await mkdtemp(join(tmpdir(), 'functions-'))
  await mkdir(join(root, 'applications/backend'), { recursive: true })
  const files = new Set([...functions.map((f) => f.entry), ...extraHandlers])
  for (const file of files) {
    await mkdir(join(root, 'applications/backend', file, '..'), { recursive: true })
    await writeFile(join(root, 'applications/backend', file), 'class X {}')
  }
  await writeFile(join(root, 'applications/backend/functions.json'), JSON.stringify({ functions }))
  if (readme !== undefined) await writeFile(join(root, 'applications/backend/README.md'), readme)
  return root
}

const quiet = async (fn) => {
  const { log, error, warn } = console
  console.log = console.error = console.warn = () => {}
  try { return await fn() } finally { Object.assign(console, { log, error, warn }) }
}

test('a correct registry gives no errors', async () => {
  const root = await repo([create, expire, record])
  const { errors, warnings } = validate({ functions: [create, expire, record] }, { backendDir: join(root, 'applications/backend') })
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
  const { errors } = validate({ functions: broken }, { backendDir: join(root, 'applications/backend') })
  const text = errors.join('\n')
  assert.match(text, /duplicate name/)
  assert.match(text, /is already served by/)
  assert.match(text, /unknown field "acces"/)
  assert.match(text, /does not match "entry"/)
  await rm(root, { recursive: true })
})

test('a name that would not fit in AWS with its prefix is an error', async () => {
  const root = await repo([create])
  const named = (length) => validate({ functions: [{ ...create, name: 'reservations-'.padEnd(length, 'x') }] }, { backendDir: join(root, 'applications/backend') }).errors
  assert.deepEqual(named(32), [])
  assert.match(named(33).join('\n'), /at most 32 characters/)
  await rm(root, { recursive: true })
})

test('requires auth for HTTP, consumes for SQS and a service that matches the module', async () => {
  const root = await repo([create, record])
  const { errors } = validate(
    { functions: [{ ...create, auth: undefined }, { ...record, consumes: undefined }, { ...expire, service: 'rides', name: 'rides-expire' }] },
    { backendDir: join(root, 'applications/backend') },
  )
  const text = errors.join('\n')
  assert.match(text, /"auth" is required for HTTP/)
  assert.match(text, /needs "consumes"/)
  assert.match(text, /must be in the module "services\/rides\/architecture\/"/)
  await rm(root, { recursive: true })
})

test('an independent Lambda has no service and lives in its own module of data-lake/architecture/ or data-marts/architecture/', async () => {
  const build = {
    name: 'build-rides-mart',
    description: 'Upserts rides.',
    entry: 'data-marts/architecture/build-rides-mart/src/main/java/com/urbanmove/datamarts/ridesmart/adapters/in/BuildRidesMartHandler.java',
    handler: 'com.urbanmove.datamarts.ridesmart.adapters.in.BuildRidesMartHandler::handleRequest',
    trigger: { type: 'sqs', queue: 'rides-mart-events' },
    consumes: ['VehicleReserved'],
  }
  const root = await repo([create, build])
  const errorsOf = (fn) => validate({ functions: [create, fn] }, { backendDir: join(root, 'applications/backend') }).errors.join('\n')
  assert.equal(errorsOf(build), '')
  assert.match(renderBlocks([build]).triggers, /\| `build-rides-mart` \| — \|/)
  assert.match(errorsOf({ ...build, name: 'build-mart' }), /must be in the module "data-lake\/architecture\/build-mart\/" or "data-marts\/architecture\/build-mart\/"/)
  assert.match(errorsOf({ ...build, entry: build.entry.replace('data-marts/', 'lambdas/') }), /"entry" must be services\/<service>/)
  assert.match(errorsOf({ ...create, name: 'reservations-other', service: undefined }), /must be in the module "data-lake\/architecture\/reservations-other\/"/)
  await rm(root, { recursive: true })
})

test('an unregistered handler is an error and an orphan consumer a warning', async () => {
  const root = await repo([create, record], { extraHandlers: [`${HANDLER_DIR}/LooseHandler.java`] })
  const registry = { functions: [create, record] }
  const { errors, warnings } = validate(registry, {
    backendDir: join(root, 'applications/backend'),
    handlerFiles: [create.entry, record.entry, `${HANDLER_DIR}/LooseHandler.java`],
  })
  assert.equal(errors.length, 1)
  assert.match(errors[0], /unregistered handler: applications\/backend\/services\/reservations\/.*LooseHandler/)
  assert.match(warnings.join('\n'), /history-record: consumes ReservationExpired/)
  await rm(root, { recursive: true })
})

test('a planned function does not need its file; if it exists, it warns', async () => {
  const root = await repo([create])
  const planned = { ...expire, status: 'planned' }
  const ok = validate({ functions: [create, planned] }, { backendDir: join(root, 'applications/backend') })
  assert.deepEqual(ok.errors, [])
  assert.deepEqual(ok.warnings, [])

  const missing = validate({ functions: [create, expire] }, { backendDir: join(root, 'applications/backend') })
  assert.match(missing.errors.join('\n'), /"entry" does not exist.*"status": "planned"/)

  const stale = validate({ functions: [{ ...create, status: 'planned' }] }, { backendDir: join(root, 'applications/backend') })
  assert.match(stale.warnings.join('\n'), /already exists; mark it as "implemented"/)

  const wrong = validate({ functions: [{ ...create, status: 'done' }] }, { backendDir: join(root, 'applications/backend') })
  assert.match(wrong.errors.join('\n'), /"status" must be/)
  await rm(root, { recursive: true })
})

test('the authorizer and sqs/cloudwatch uses are valid; an authorizer does not accept auth', async () => {
  const root = await repo([create])
  const authorizer = { ...expire, name: 'reservations-authorize', status: 'planned', trigger: { type: 'authorizer' }, publishes: undefined,
    uses: [{ kind: 'sqs', name: 'dead-letter-queues', access: 'read' }, { kind: 'cloudwatch', name: 'metrics', access: 'read' }] }
  assert.deepEqual(validate({ functions: [create, authorizer] }, { backendDir: join(root, 'applications/backend') }).errors, [])
  const bad = validate({ functions: [{ ...authorizer, auth: ['users'] }] }, { backendDir: join(root, 'applications/backend') })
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
  const first = await readFile(join(root, 'applications/backend/README.md'), 'utf8')
  assert.match(first, /Own text\./)
  assert.match(first, /<!-- functions:routes:start -->/)
  assert.equal(await quiet(() => run('check', root)), 0)

  await quiet(() => run('sync', root))
  assert.equal(await readFile(join(root, 'applications/backend/README.md'), 'utf8'), first)

  await writeFile(join(root, 'applications/backend/functions.json'), JSON.stringify({ functions: [create, expire, record, { ...create, name: 'reservations-cancel', entry: `${HANDLER_DIR}/CancelReservationHandler.java`, handler: 'com.urbanmove.reservations.adapters.in.CancelReservationHandler::handleRequest', trigger: { type: 'http', method: 'POST', path: '/reservations/{id}/cancel' } }] }))
  await writeFile(join(root, 'applications/backend', `${HANDLER_DIR}/CancelReservationHandler.java`), 'class X {}')
  assert.equal(await quiet(() => run('check', root)), 1)
  await quiet(() => run('sync', root))
  assert.match(await readFile(join(root, 'applications/backend/README.md'), 'utf8'), /reservations-cancel/)
  await rm(root, { recursive: true })
})

test('sync does not touch the README if the registry is invalid', async () => {
  const root = await repo([create], { readme: '# backend\n' })
  await writeFile(join(root, 'applications/backend/functions.json'), JSON.stringify({ functions: [{ ...create, trigger: { type: 'http', method: 'POST' } }] }))
  assert.equal(await quiet(() => run('sync', root)), 1)
  assert.equal(await readFile(join(root, 'applications/backend/README.md'), 'utf8'), '# backend\n')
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
  assert.deepEqual(validate({ functions: [create, rules, post, once, call] }, { backendDir: join(root, 'applications/backend') }).errors, [])
  const bad = validate({ functions: [{ ...create, auth: ['maintenance'] }, { ...rules, consumes: undefined }, { ...post, trigger: { type: 'cognito', event: 'Nope' } }] }, { backendDir: join(root, 'applications/backend') })
  const text = bad.errors.join('\n')
  assert.match(text, /"auth" only accepts/)
  assert.match(text, /kinesis trigger needs "consumes"/)
  assert.match(text, /"trigger.event" must be one of/)
  await rm(root, { recursive: true })
})

test('an s3 use can be limited to a prefix, which appears in the README', async () => {
  const root = await repo([create])
  const using = (use) => ({ ...create, uses: [use] })
  const errorsOf = (use) => validate({ functions: [using(use)] }, { backendDir: join(root, 'applications/backend') }).errors.join('\n')
  const raw = { kind: 's3', name: 'datalake', prefix: 'raw/events/', access: 'write' }
  assert.equal(errorsOf(raw), '')
  assert.match(renderBlocks([using(raw)]).permissions, /datalake\/raw\/events\/ \(S3: write\)/)
  assert.match(errorsOf({ ...raw, prefix: 'raw' }), /must be folders that end in/)
  assert.match(errorsOf({ ...raw, prefix: '*/' }), /must be folders that end in/)
  assert.match(errorsOf({ ...raw, kind: 'dynamodb' }), /only applies to s3/)
  await rm(root, { recursive: true })
})

test('a mart can live in Aurora or Neptune, and the README names the database', async () => {
  const root = await repo([create])
  const using = (use) => ({ ...create, uses: [use] })
  const errorsOf = (use) => validate({ functions: [using(use)] }, { backendDir: join(root, 'applications/backend') }).errors.join('\n')
  const fleet = { kind: 'aurora', name: 'fleet-mart', access: 'read' }
  const rides = { kind: 'neptune', name: 'rides-mart', access: 'readwrite' }
  assert.equal(errorsOf(fleet), '')
  assert.equal(errorsOf(rides), '')
  assert.match(renderBlocks([using(fleet)]).permissions, /fleet-mart \(Aurora: read\)/)
  assert.match(renderBlocks([using(rides)]).permissions, /rides-mart \(Neptune: read and write\)/)
  assert.match(errorsOf({ ...fleet, kind: 'oracle' }), /must be \{ kind:/)
  await rm(root, { recursive: true })
})

test('queue triggers accept batch settings within the limits of Lambda', async () => {
  const root = await repo([record])
  const errorsOf = (batch) => validate({ functions: [{ ...record, trigger: { ...record.trigger, ...batch } }] }, { backendDir: join(root, 'applications/backend') }).errors.join('\n')
  assert.equal(errorsOf({ batchSize: 1000, batchWindowSeconds: 60, maxConcurrency: 2 }), '')
  assert.match(errorsOf({ batchSize: 1000 }), /needs "trigger.batchWindowSeconds"/)
  assert.match(errorsOf({ batchWindowSeconds: 301 }), /between 0 and 300/)
  assert.match(errorsOf({ maxConcurrency: 1 }), /between 2 and 1000/)
  await rm(root, { recursive: true })
})

test('handlers must live in the adapters.in package (ADR-0007)', () => {
  const outside = { ...create, entry: create.entry.replace('adapters/in/', ''), handler: create.handler.replace('adapters.in.', ''), status: 'planned' }
  const { errors } = validate({ functions: [outside] }, { backendDir: '/nonexistent' })
  assert.equal(errors.length, 1)
  assert.match(errors[0], /adapters\.in/)
})

test('a queue filled by the API needs a route instead of events', async () => {
  const readings = { ...record, trigger: { type: 'sqs', queue: 'readings', route: 'POST /readings', retentionDays: 1 } }
  const { consumes, ...withoutEvents } = readings
  const root = await repo([withoutEvents])
  const errorsOf = (fn) => validate({ functions: [].concat(fn) }, { backendDir: join(root, 'applications/backend') }).errors
  assert.deepEqual(errorsOf(withoutEvents), [])
  assert.match(errorsOf(readings).join(), /"consumes" only applies/)
  assert.match(errorsOf({ ...withoutEvents, trigger: { ...readings.trigger, route: 'readings' } }).join(), /"trigger.route" must be/)
  assert.match(errorsOf({ ...withoutEvents, trigger: { ...readings.trigger, retentionDays: 30 } }).join(), /"retentionDays" must be/)
  assert.match(errorsOf([withoutEvents, { ...create, trigger: { type: 'http', method: 'POST', path: '/readings' } }]).join(), /already served by/)
  await rm(root, { recursive: true })
})
