# data-marts

One Maven module and one jar per Lambda that builds a data mart, in `architecture/` (`build-fleet-mart/`, `build-rides-mart/`...).
None is written yet: their design is in [functions.json](../functions.json). They are the only Lambdas that write marts
([ADR-0003](../../../documents/adr/0003-stateless-services-and-race-guards.md)).

Each one follows the hexagonal packages of the [backend README](../README.md). The tables of the marts are described in
[the data model](../../../documents/data-model.md).
