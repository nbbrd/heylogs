# Configuration file

Heylogs supports hierarchical configuration through `heylogs.properties` files, similar to [Lombok's configuration system](https://projectlombok.org/features/configuration). Configuration files are discovered by walking up the directory tree, with child configurations overriding parent values. Configuration can also be embedded in the changelog [front matter](#front-matter).

## Quick start

Create a `heylogs.properties` file in your project root:

```properties
# Basic configuration
versioning=semver
tagging=prefix:v
forge=github
```

Heylogs automatically discovers and applies this configuration when run from any subdirectory.

## File location and discovery

### Search process

Heylogs searches for `heylogs.properties` files by:
1. Starting from the **changelog file's directory** (or current directory)
2. Walking **up the directory tree** to the filesystem root
3. Loading all discovered files in **parent-to-child order**
4. Merging configurations with **child values taking precedence**

### Example directory structure

```
/project/                          # heylogs.properties (versioning=semver)
├── heylogs.properties
├── module-a/                      # heylogs.properties (forge=github)
│   ├── heylogs.properties
│   └── CHANGELOG.md              # Uses: semver + github
└── module-b/                      # heylogs.properties (forge=gitlab)
    ├── heylogs.properties
    └── CHANGELOG.md              # Uses: semver + gitlab
```

When checking `module-a/CHANGELOG.md`:
- Loads `/project/heylogs.properties` (versioning=semver)
- Loads `/project/module-a/heylogs.properties` (forge=github)
- Merges: `versioning=semver, forge=github`

## Configuration properties

### Available properties

| Property     | Description                  | Example                                      |
|--------------|------------------------------|----------------------------------------------|
| `versioning` | Version validation scheme    | `semver`, `calver:YYYY.MM.DD`, `regex:^\d+$` |
| `tagging`    | Tag naming strategy          | `prefix:v`                                   |
| `forge`      | Source code hosting platform | `github`, `gitlab`, `forgejo`                |
| `rules`      | Rule severity overrides      | `no-empty-group:WARN,https:OFF`              |
| `domains`    | Custom forge domains         | `git.company.com:gitlab,internal.org:github` |

### Property details

#### versioning
Specifies how version numbers are validated.

```properties
# Semantic Versioning
versioning=semver

# Calendar Versioning
versioning=calver:YYYY.MM.DD

# Custom regex
versioning=regex:^v?\d+\.\d+$
```

#### tagging
Defines tag prefix for version references.

```properties
# Tags like v1.0.0, v2.1.3
tagging=prefix:v

# Tags without prefix: 1.0.0, 2.1.3
tagging=prefix:
```

#### forge
Specifies the default forge for link validation.

```properties
forge=github   # GitHub
forge=gitlab   # GitLab
forge=forgejo  # Forgejo
```

#### rules
Comma-separated list of rule severity overrides.

```properties
# Multiple rules
rules=no-empty-group:WARN,https:OFF,release-date:ERROR

# Disable a rule
rules=dot-space-link-style:OFF
```

#### domains
Comma-separated list of domain-to-forge mappings.

```properties
# Map custom domains to forges
domains=git.company.com:gitlab,code.internal.org:github

# Multiple custom domains
domains=gitlab.mycompany.com:gitlab,github.enterprise.com:github
```

## Hierarchical configuration

### Merging rules

When multiple `heylogs.properties` files exist in the directory hierarchy:

**Simple Properties** (versioning, tagging, forge):
- Child value **replaces** parent value
- If child doesn't specify, parent value is inherited

**List Properties** (rules, domains):
- Child list **completely replaces** parent list
- Empty child list removes parent list

### Example: multi-level override

```
/company/
├── heylogs.properties          # Root config
│   versioning=semver
│   forge=github
│   rules=https:ERROR
│
├── backend/
│   ├── heylogs.properties      # Backend config
│   │   forge=gitlab
│   │   rules=https:WARN,no-empty-release:ERROR
│   │
│   └── api/
│       └── CHANGELOG.md
│
└── frontend/
    ├── heylogs.properties      # Frontend config
    │   tagging=prefix:v
    │
    └── CHANGELOG.md
```

**For `/company/backend/api/CHANGELOG.md`:**
```properties
versioning=semver              # From root
forge=gitlab                   # Overridden by backend
rules=https:WARN,no-empty-release:ERROR  # Replaced by backend (https changed from ERROR to WARN)
tagging=(not set)              # Not inherited from frontend
```

**For `/company/frontend/CHANGELOG.md`:**
```properties
versioning=semver              # From root
forge=github                   # From root
tagging=prefix:v              # From frontend
rules=https:ERROR             # From root
```

## Stop bubbling

Prevent searching parent directories using `config.stopBubbling`:

```properties
# Stop looking for parent configs
config.stopBubbling=true

versioning=semver
forge=github
```

**Use Cases:**
- Monorepo with independent modules
- Isolated subprojects
- Test directories with different rules

## Front matter

Configuration can also be embedded in the YAML front matter of the changelog itself, under a `heylogs` entry:

```markdown
---
heylogs:
  versioning: semver
  forge: github
  tagging: prefix:v
---

# Changelog
...
```

This is equivalent to a `heylogs.properties` file in the same directory:

```properties
versioning=semver
forge=github
tagging=prefix:v
```

The same properties are available (except `config.stopBubbling`). Lists can be written as comma-separated values, flow sequences or block sequences:

```yaml
heylogs:
  rules: https:OFF,no-empty-group:WARN
  domains: [git.company.com:gitlab, code.internal.org:github]
```

```yaml
heylogs:
  rules:
    - https:OFF
    - no-empty-group:WARN
```

Other front matter entries are ignored. Only a small subset of YAML is supported: values are plain or quoted scalars, and comments (`#`) are allowed. An invalid `heylogs` entry is reported as an error.

### Precedence

From lowest to highest precedence:
1. `heylogs.properties` files (parent to child)
2. Changelog front matter
3. Command-line options or Maven parameters

## No-config option

Heylogs commands can ignore configuration files and changelog front matter by using the `--no-config` option, allowing full control via command-line arguments.

**CLI usage:**
```bash
heylogs check --no-config --versioning semver --forge github
```

**Maven plugin:**
```xml
<configuration>
    <noConfig>true</noConfig>
    <versioning>semver</versioning>
</configuration>
```

**Maven command-Line:**
```bash
mvn heylogs:check -Dheylogs.noConfig=true
```

**Use cases:**
- **CI/CD pipelines** - Explicit configuration without hidden file dependencies
- **Testing** - Isolate test runs from project configuration
- **Debugging** - Determine if issues stem from config files
- **Override all** - Bypass entire config hierarchy when needed

---

[← Back to README](../README.md)
