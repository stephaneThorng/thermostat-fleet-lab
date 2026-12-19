# Deviations from the conventions

Known gaps between this repository and `docs/conventions/`. New code follows the conventions and the examples file;
the code listed here is left as is outside a task that asks to fix it. Read only the lines whose *Where* names a file
you change. Remove a line when its gap is fixed.

## Rules adapted for this repository
| Rule | Decision |
|---|---|
| HEXA-001 to HEXA-006 | Not applicable: the repository declares its own architecture in `AGENTS.md` (ARCH-010), imposed by the brief, with outbound ports in `domain/port` instead of `application/port/outbound`. Outbound ports keep the HEXA-004 suffix (`InstallationRepositoryPort`). A use case is one concrete class named `<Action>UseCase` (`ScheduleInstallationUseCase`), with no interface and no `Service` implementation: there is no second implementation (PRAC-010). |
| ARCH-008 | Paths without version (`/installations`, `/devices`): imposed by the brief, internal lab API. Problem Details still apply. |

## To fix first
| Rule | Where | Gap |
|---|---|---|

## Other gaps
| Rule | Where | Gap |
|---|---|---|
