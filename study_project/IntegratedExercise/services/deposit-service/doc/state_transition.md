| Current state | Meaning | What allows it to advance? | Next state |
|---|---|---|---|
| `RESERVING_FUNDS` | Waiting for funds reservation | Transfer-service confirms reservation succeeded | `CREATING_DEPOSIT` |
| `CREATING_DEPOSIT` | Creating the pending deposit contract | The pending contract is saved successfully | `CAPTURING_FUNDS` |
| `CAPTURING_FUNDS` | Waiting for the reserved money to be deducted | Transfer-service confirms capture succeeded | `ACTIVATING_DEPOSIT` |
| `ACTIVATING_DEPOSIT` | Activating the funded deposit | Contract activation commits successfully | `COMPLETED` |