# StepDown Documentation Index

## Quick Navigation

### For New Developers
Start here to get up and running:
1. [Development Setup Guide](guides/DEVELOPMENT_SETUP.md) - Set up your development environment
2. [Architecture Overview](ARCHITECTURE.md) - Understand the system design
3. [Data Flow](DATA_FLOW.md) - Learn how data moves through the app

### For Understanding Decisions
Why things are built the way they are:
- [Architecture Decision Records (ADRs)](adr/) - Technical decisions and rationale

### For Development
Working on features and fixing bugs:
- [Testing Strategy](TESTING.md) - How to test your code
- [Troubleshooting Guide](TROUBLESHOOTING.md) - Solutions to common problems
- [Code Style Guide](guides/CODE_STYLE.md) - Coding standards (TODO)

### For Project Context
Understanding the product:
- [Build Plan](../StepDownBuildPlan.md) - Product requirements and specifications
- [CLAUDE.md](../CLAUDE.md) - Guidance for AI assistants working on this codebase

---

## Documentation Structure

```
docs/
├── README.md                          # Documentation overview and standards
├── DOCUMENTATION_INDEX.md             # This file - quick navigation
├── ARCHITECTURE.md                    # System architecture and design
├── DATA_FLOW.md                       # Data flow for all major use cases
├── TESTING.md                         # Testing strategy and procedures
├── TROUBLESHOOTING.md                 # Common issues and solutions
│
├── adr/                               # Architecture Decision Records
│   ├── 001-exact-alarm-manager.md     # Why we use setExactAndAllowWhileIdle
│   ├── 002-encrypted-shared-preferences.md  # Why we encrypt alarm state
│   ├── 004-linear-taper-never-resets.md    # Why taper never resets
│   └── 006-dynamic-permissions.md     # Why we request permissions dynamically
│
├── api/                               # API documentation (TODO)
│   ├── ALARM_SYSTEM.md
│   ├── DATA_LAYER.md
│   ├── EXPORT_SYSTEM.md
│   └── BACKUP_SYSTEM.md
│
└── guides/                            # How-to guides
    ├── DEVELOPMENT_SETUP.md           # Getting started with development
    ├── TESTING_GUIDE.md               # Practical testing instructions (TODO)
    ├── RELEASE_PROCESS.md             # How to build and release (TODO)
    └── CODE_STYLE.md                  # Coding standards (TODO)
```

---

## Key Documents by Purpose

### 🏗️ Architecture & Design

| Document | Purpose | Read When |
|----------|---------|-----------|
| [ARCHITECTURE.md](ARCHITECTURE.md) | Understand system design, components, layers | Starting work on any component |
| [DATA_FLOW.md](DATA_FLOW.md) | Understand how data flows through the system | Working on data-related features |
| [ADR-001: Exact Alarms](adr/001-exact-alarm-manager.md) | Why we use exact alarms | Working on alarm scheduling |
| [ADR-002: Encrypted Prefs](adr/002-encrypted-shared-preferences.md) | Why we encrypt alarm state | Working on persistence |
| [ADR-004: Linear Taper](adr/004-linear-taper-never-resets.md) | Why taper never resets | Working on taper logic |
| [ADR-006: Dynamic Permissions](adr/006-dynamic-permissions.md) | Why we request permissions dynamically | Working on permissions |

### 🧪 Testing

| Document | Purpose | Read When |
|----------|---------|-----------|
| [TESTING.md](TESTING.md) | Complete testing strategy | Writing any tests |
| [Testing Guide](guides/TESTING_GUIDE.md) | Practical testing instructions | Running or debugging tests |

### 🛠️ Development

| Document | Purpose | Read When |
|----------|---------|-----------|
| [Development Setup](guides/DEVELOPMENT_SETUP.md) | Set up development environment | First time setting up project |
| [Troubleshooting](TROUBLESHOOTING.md) | Fix common issues | Encountering problems |
| [Code Style](guides/CODE_STYLE.md) | Follow coding standards | Writing code |

### 📦 Release

| Document | Purpose | Read When |
|----------|---------|-----------|
| [Release Process](guides/RELEASE_PROCESS.md) | Build and release | Preparing a release |

### 📋 Product

| Document | Purpose | Read When |
|----------|---------|-----------|
| [Build Plan](../StepDownBuildPlan.md) | Product requirements | Understanding feature scope |
| [CLAUDE.md](../CLAUDE.md) | AI assistant guidance | Using Claude Code on this project |

---

## Documentation by Role

### Backend/Data Layer Developer
1. [DATA_FLOW.md](DATA_FLOW.md) - How data flows
2. [ARCHITECTURE.md](ARCHITECTURE.md) - Data layer architecture
3. [ADR-002](adr/002-encrypted-shared-preferences.md) - Storage decisions
4. [TESTING.md](TESTING.md) - Testing database logic

### Alarm/System Integration Developer
1. [ADR-001](adr/001-exact-alarm-manager.md) - Alarm scheduling
2. [DATA_FLOW.md](DATA_FLOW.md) - Alarm trigger flow
3. [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - Alarm issues
4. [TESTING.md](TESTING.md) - Manual alarm testing

### UI Developer
1. [ARCHITECTURE.md](ARCHITECTURE.md) - UI layer architecture
2. [DATA_FLOW.md](DATA_FLOW.md) - UI state updates
3. [TESTING.md](TESTING.md) - Espresso testing
4. [Code Style](guides/CODE_STYLE.md) - UI coding standards

### Business Logic Developer
1. [ADR-004](adr/004-linear-taper-never-resets.md) - Taper calculation
2. [DATA_FLOW.md](DATA_FLOW.md) - Business logic flows
3. [TESTING.md](TESTING.md) - Unit testing strategy

### QA/Tester
1. [TESTING.md](TESTING.md) - Complete testing strategy
2. [Testing Guide](guides/TESTING_GUIDE.md) - How to run tests
3. [TROUBLESHOOTING.md](TROUBLESHOOTING.md) - Known issues

---

## Documentation Maintenance

### When to Update Documentation

**After Code Changes:**
- Update relevant API docs if public interfaces change
- Update DATA_FLOW.md if data flow changes
- Update TROUBLESHOOTING.md if you fix a tricky bug

**After Architecture Changes:**
- Create new ADR (use template in README.md)
- Update ARCHITECTURE.md if components change

**After Adding Features:**
- Update relevant sections in DATA_FLOW.md
- Update TESTING.md with new test cases
- Update guides if setup/workflow changes

**Before Release:**
- Review all documentation for accuracy
- Update version numbers and dates
- Check that code examples still compile

### Documentation Review Checklist

Before considering documentation complete:
- [ ] All ADRs reflect current architecture
- [ ] Code examples in docs match actual code
- [ ] Links between documents work
- [ ] Diagrams are up to date
- [ ] Testing docs cover all test types
- [ ] Troubleshooting covers issues found in development

---

## Missing Documentation (TODO)

These documents are referenced but not yet created:

### High Priority
- [ ] `api/ALARM_SYSTEM.md` - Detailed alarm system API
- [ ] `api/DATA_LAYER.md` - Room database API reference
- [ ] `guides/TESTING_GUIDE.md` - Practical testing how-tos
- [ ] `guides/CODE_STYLE.md` - Kotlin/Android code style

### Medium Priority
- [ ] `api/EXPORT_SYSTEM.md` - Export system API
- [ ] `api/BACKUP_SYSTEM.md` - Drive backup API
- [ ] `guides/RELEASE_PROCESS.md` - How to build/release

### Low Priority (Post-MVP)
- [ ] User documentation / FAQ
- [ ] Play Store listing copy
- [ ] Privacy policy document
- [ ] Contributing guidelines

---

## Finding What You Need

### By Task

**"I need to fix the alarm not firing"**
→ [TROUBLESHOOTING.md](TROUBLESHOOTING.md#alarm-issues)

**"I need to understand the taper logic"**
→ [ADR-004](adr/004-linear-taper-never-resets.md)

**"I need to add a new feature"**
→ [ARCHITECTURE.md](ARCHITECTURE.md) → [DATA_FLOW.md](DATA_FLOW.md) → [TESTING.md](TESTING.md)

**"I need to write tests"**
→ [TESTING.md](TESTING.md)

**"I'm stuck on a build error"**
→ [TROUBLESHOOTING.md](TROUBLESHOOTING.md#build-issues)

**"I want to understand why we made a decision"**
→ [ADRs](adr/)

**"I'm new to the project"**
→ [Development Setup](guides/DEVELOPMENT_SETUP.md) → [ARCHITECTURE.md](ARCHITECTURE.md)

### By Component

**Alarm Scheduling**
- [ADR-001](adr/001-exact-alarm-manager.md)
- [ARCHITECTURE.md - System Integration Layer](ARCHITECTURE.md#4-system-integration-layer)
- [DATA_FLOW.md - Alarm Trigger Flow](DATA_FLOW.md#2-daily-alarm-trigger-flow)

**Database/Persistence**
- [ADR-002](adr/002-encrypted-shared-preferences.md)
- [ARCHITECTURE.md - Data Layer](ARCHITECTURE.md#3-data-layer)
- [TROUBLESHOOTING.md - Database Issues](TROUBLESHOOTING.md#database-issues)

**Taper Logic**
- [ADR-004](adr/004-linear-taper-never-resets.md)
- [ARCHITECTURE.md - Domain Layer](ARCHITECTURE.md#2-domain-layer)
- [DATA_FLOW.md - State Transitions](DATA_FLOW.md#10-data-state-transitions)

**Permissions**
- [ADR-006](adr/006-dynamic-permissions.md)
- [TROUBLESHOOTING.md - Permission Issues](TROUBLESHOOTING.md#permission-issues)

**Export/Backup**
- [DATA_FLOW.md - Export Flow](DATA_FLOW.md#7-export-flow)
- [DATA_FLOW.md - Backup Flow](DATA_FLOW.md#8-backup-flow)

---

## Contributing to Documentation

### Documentation Standards

1. **Keep it current**: Update docs when code changes
2. **Be specific**: Include code examples and file paths
3. **Explain why**: Don't just document what, explain why
4. **Use diagrams**: Text-based diagrams help visualize
5. **Cross-reference**: Link related documents
6. **Test examples**: Ensure code examples compile

### Writing ADRs

Use the template in [README.md](README.md) when creating new ADRs.

ADRs should be:
- **Immutable**: Don't edit old ADRs, supersede them with new ones
- **Specific**: Focus on one decision
- **Contextual**: Explain the problem space
- **Consequences**: List positive, negative, and risks

### Markdown Standards

- Use GitHub-flavored Markdown
- 120 character line width
- Code blocks with language tags
- Tables for structured data
- Diagrams using ASCII art

---

## Getting Help

**Can't find what you need?**
1. Search documentation: `grep -r "keyword" docs/`
2. Check TROUBLESHOOTING.md for common issues
3. Review related ADRs for context
4. Ask in team chat / GitHub discussions

**Documentation is outdated or wrong?**
1. Check git history to see when it changed
2. Update the documentation
3. Submit PR with "docs:" prefix in commit message

---

**Last Updated:** 2025-10-30
**Documentation Version:** 1.0 (MVP)
