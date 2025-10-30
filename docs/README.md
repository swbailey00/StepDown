# StepDown Documentation

Complete documentation for the StepDown Android application.

## Documentation Structure

```
docs/
├── README.md                          # This file - documentation overview
├── ARCHITECTURE.md                    # High-level architecture overview
├── DATA_FLOW.md                       # Data flow diagrams and explanations
├── TESTING.md                         # Testing strategy and procedures
├── TROUBLESHOOTING.md                 # Common issues and solutions
├── adr/                               # Architecture Decision Records
│   ├── 001-exact-alarm-manager.md
│   ├── 002-encrypted-shared-preferences.md
│   ├── 003-no-foreground-service.md
│   ├── 004-linear-taper-never-resets.md
│   ├── 005-room-unencrypted.md
│   ├── 006-dynamic-permissions.md
│   └── 007-workmanager-maintenance.md
├── api/                               # API and code documentation
│   ├── ALARM_SYSTEM.md
│   ├── DATA_LAYER.md
│   ├── EXPORT_SYSTEM.md
│   └── BACKUP_SYSTEM.md
└── guides/
    ├── DEVELOPMENT_SETUP.md           # Getting started with development
    ├── TESTING_GUIDE.md               # How to run and write tests
    ├── RELEASE_PROCESS.md             # How to build and release
    └── CODE_STYLE.md                  # Coding standards and conventions
```

## Quick Links

### For New Developers
1. Start with [ARCHITECTURE.md](ARCHITECTURE.md) for the big picture
2. Read [guides/DEVELOPMENT_SETUP.md](guides/DEVELOPMENT_SETUP.md) to set up your environment
3. Review [DATA_FLOW.md](DATA_FLOW.md) to understand how data moves through the app
4. Check [guides/CODE_STYLE.md](guides/CODE_STYLE.md) for coding standards

### For Understanding Key Decisions
- Read the ADRs in `adr/` to understand why specific technical choices were made
- Each ADR explains the context, decision, and consequences of architectural choices

### For Testing
- [TESTING.md](TESTING.md) - Overall testing strategy
- [guides/TESTING_GUIDE.md](guides/TESTING_GUIDE.md) - Practical testing instructions

### For Troubleshooting
- [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - Common issues and their solutions

### For API Reference
- `api/` directory contains detailed documentation for each major system

## Documentation Standards

### When to Update Documentation
- **Architecture changes**: Update ARCHITECTURE.md and create an ADR
- **New features**: Update relevant API docs and DATA_FLOW.md
- **Bug fixes**: Update TROUBLESHOOTING.md if it's a common issue
- **Testing changes**: Update TESTING.md and guides/TESTING_GUIDE.md
- **Build/release changes**: Update guides/RELEASE_PROCESS.md

### How to Write ADRs
Use this template for new Architecture Decision Records:

```markdown
# ADR-XXX: [Title]

Date: YYYY-MM-DD

## Status
[Proposed | Accepted | Deprecated | Superseded by ADR-XXX]

## Context
What is the issue we're facing? What constraints exist?

## Decision
What did we decide to do?

## Consequences
What are the positive and negative outcomes?
- Positive: ...
- Negative: ...
- Risks: ...
```

### Documentation Review Checklist
Before considering documentation complete:
- [ ] All ADRs are up to date with current architecture
- [ ] API docs match the actual code implementation
- [ ] Testing docs include all test types (unit, integration, manual)
- [ ] Troubleshooting guide covers issues encountered during development
- [ ] Code examples compile and run successfully
- [ ] Links between documents are working
- [ ] ARCHITECTURE.md reflects the current state of the system

## Contributing to Documentation

1. **Keep it current**: Update docs when code changes
2. **Be specific**: Include code examples, file paths, and line numbers
3. **Explain why**: Don't just document what the code does, explain why it does it
4. **Use diagrams**: Text-based diagrams help visualize complex flows
5. **Cross-reference**: Link related documents together
6. **Version important changes**: Note when major architectural changes occur

## Documentation Maintenance

This documentation should be reviewed and updated:
- After each major feature addition
- Before each release
- When onboarding new developers
- When architectural decisions change

Last major update: 2025-10-30
