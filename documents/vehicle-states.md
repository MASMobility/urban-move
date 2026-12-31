# Vehicle states

The life cycle of a vehicle: which event causes each change and which service validates it (assignment, section 5).
The schema is `VehicleStatus` in [`documents/contracts/`](contracts/).

No service stores the status. The service in the last column decides whether the change is allowed and publishes the
event. The Fleet mart then shows it when the lake is rebuilt, minutes later; the table of Availability, planned, will follow the events in
seconds (ADR-0003). Both apply the rules below; in the Fleet mart they are the classes `StatusTransitions` and `VehicleLife`.

## States

The nine states of the assignment, and two more: `check_up` and `relocating`. The code and the contracts use the same names, in
lower case in the data. Maintenance is the general word: a maintenance order is a recharge, a repair or a check-up, and each one has its state.

| State | Meaning |
| --- | --- |
| `available` | Can be reserved or ridden. |
| `reserved` | Held for one user. |
| `in_use` | In a ride. |
| `low_battery` | Cannot be reserved. Waits for staff to withdraw it for recharging. |
| `withdrawn` | Taken off the street by staff, with no maintenance order. |
| `charging` | Off the street with a recharge order. |
| `repairing` | Off the street with a repair order. |
| `check_up` (added) | Off the street with a check-up order. |
| `relocating` (added) | Being moved to another zone. |
| `ready_for_service` | The work is finished; waits to go back on the street. |
| `retired` | Permanently out of the fleet. |

## Transitions

| From | To | Event | Validated by | Check |
| --- | --- | --- | --- | --- |
| (new) | `available` | `VehiclePurchased` | Acquisitions | `vehicleId` comes from the serial number, so a retry is the same vehicle. |
| `available` | `reserved` | `VehicleReserved` | Reservations | Conditional write: only if the vehicle has no reservation. |
| `reserved` | `available` | `ReservationCancelled`, `ReservationExpired` | Reservations | Conditional write: only if it is still that reservation. |
| `reserved` | `in_use` | `RideStarted` | Rides | Reservations converts the reservation first, with a conditional write. |
| `in_use` | `available` | `RideFinished` | Rides | The vehicle is inside the destination zone the user states. |
| `available` | `low_battery` | `VehicleBatteryLow` | Telemetry | The reading is under the battery threshold. |
| `available`, `reserved`, `low_battery` | `low_battery` | `VehicleWithdrawnForMaintenance`, reason `battery_low` | Maintenance orders | One open order per vehicle (lock item). |
| `available`, `reserved`, `low_battery`, `withdrawn` | `charging`, `repairing`, `check_up` | `VehicleWithdrawnForMaintenance`, any other reason | Maintenance orders | One open order per vehicle (lock item). |
| `low_battery` | `charging` | `MaintenanceOrderUpdated` (`in_progress`) | Maintenance orders | Order version (`If-Match`). |
| `charging`, `repairing`, `check_up` | `ready_for_service` | `MaintenanceOrderUpdated` (`ready`) | Maintenance orders | Order version. |
| `ready_for_service` | `available` | `VehicleReturnedToService` | Maintenance orders | The order is `ready`, and the order version. |
| `low_battery`, `charging`, `repairing`, `check_up`, `ready_for_service` | `available` | `MaintenanceOrderUpdated` (`cancelled`) | Maintenance orders | Order version. |
| `available`, `reserved` | `relocating` | `RelocationOrderUpdated` (`in_progress`) | Relocation orders | Order version. |
| `relocating` | `available` | `RelocationOrderCompleted`, `RelocationOrderUpdated` (`cancelled`) | Relocation orders | Order version. |
| `available` | `withdrawn` | `VehicleStatusChanged` (`withdrawn`) | Availability | Its table shows it `available`. |
| `withdrawn` | `available` | `VehicleStatusChanged` (`available`) | Availability | Its table shows it `withdrawn`. |
| any except `in_use` and `retired` | `retired` | `VehicleRetired` | Inventory | The Fleet mart does not show it `in_use` or `retired`. |

## Rules for the Fleet mart builder

- **An event only changes the status from one of its "From" states.** For example, a `ReservationCancelled` that
  arrives after `VehicleWithdrawnForMaintenance` does not make the vehicle available again.
- **Low battery is remembered.** `VehicleBatteryLow` always sets the `low_battery` condition. While the condition is
  set, every change to `available` goes to `low_battery` instead. A finished recharge clears it (`VehicleReturnedToService` with
  `recharge`). When the telemetry arrives, a reading above the threshold will too.
- **A ride is never interrupted.** If an order is opened while the vehicle is `in_use`, the status changes when
  `RideFinished` arrives.

## Example: a low battery (assignment, section 11.2)

1. Telemetry publishes `VehicleBatteryLow`: the vehicle is `low_battery`.
2. The maintenance detection Lambda opens a recharge order.
3. Staff withdraw the vehicle and start the order (`in_progress`): `charging`.
4. Staff finish the recharge (`ready`): `ready_for_service`.
5. Staff leave it in a zone and complete the order (`completed`): `available`.
