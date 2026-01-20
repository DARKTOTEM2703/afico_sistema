# 🔐 SECURITY GUIDELINES - Afico Core Banking

## Critical Security Practices

### 1. Environment Variables (NEVER Hardcode Secrets)

**❌ WRONG - DO NOT DO THIS:**
```properties
spring.datasource.password=my_password_123
app.jwt.secret=my-jwt-secret-key
stripe.api.key=sk_live_xxxxxxxx
```

**✅ CORRECT:**
```properties
spring.datasource.password=${DB_PASSWORD}
app.jwt.secret=${JWT_SECRET}
stripe.api.key=${STRIPE_API_KEY}
```

### 2. Setup Local Development

```bash
# 1. Copy .env.example to .env (NEVER commit .env)
cp .env.example .env

# 2. Edit .env with your actual values
nano .env

# 3. Load environment variables (before running app)
export $(cat .env | xargs)

# 4. Run application (will use env vars)
./mvnw spring-boot:run
```

### 3. Pre-commit Hook Protection

A Git hook automatically blocks commits with sensitive data.

**What it checks for:**
- Database passwords
- API keys (AWS, Stripe, Mercado Pago)
- JWT secrets
- Private keys
- `.env` files

**If hook blocks your commit:**
```bash
# Fix the issue (remove sensitive data)
# Then try again normally
git commit -m "your message"

# Only bypass if ABSOLUTELY necessary (not recommended):
git commit --no-verify
```

### 4. Sensitive Data Categories

| Data Type | Storage | Example |
|-----------|---------|---------|
| DB Passwords | .env only | `DB_PASSWORD=secure_pass` |
| API Keys | .env only | `STRIPE_API_KEY=sk_live_xxx` |
| JWT Secret | .env only | `JWT_SECRET=min_32_chars` |
| AWS Credentials | .env only | `AWS_ACCESS_KEY_ID=xxx` |
| Private Keys | .env only | Never in repo |

### 5. Production Deployment

**Using Docker:**
```dockerfile
# Pass env vars at runtime
docker run -e DB_PASSWORD=$DB_PASSWORD \
           -e JWT_SECRET=$JWT_SECRET \
           afico-core-banking:latest
```

**Using AWS Secrets Manager:**
```bash
# Store secrets securely, retrieve at runtime
aws secretsmanager get-secret-value --secret-id afico/prod
```

**Using Kubernetes Secrets:**
```yaml
apiVersion: v1
kind: Secret
metadata:
  name: afico-secrets
type: Opaque
stringData:
  DB_PASSWORD: secure_password
  JWT_SECRET: secret_key
```

### 6. CI/CD Pipeline (GitHub Actions)

```yaml
# .github/workflows/build.yml
env:
  DB_PASSWORD: ${{ secrets.DB_PASSWORD }}
  JWT_SECRET: ${{ secrets.JWT_SECRET }}
  STRIPE_API_KEY: ${{ secrets.STRIPE_API_KEY }}

steps:
  - run: mvn clean install
```

### 7. Audit & Monitoring

**Check if secrets leaked:**
```bash
# Scan git history for secrets
git log --source --all -S "password" | head -20

# Use TruffleHog to scan for secrets
pip install truffleHog
truffleHog filesystem . --json

# Use GitGuardian
# Install: pip install gitguardian-ggshield
# Scan: ggshield secret scan path .
```

### 8. If You Accidentally Commit Secrets

**Immediately:**
1. Revoke/rotate the exposed secret
2. Remove from git history:
```bash
# Remove file from all history
git filter-branch --tree-filter 'rm -f .env' -f HEAD

# Force push (⚠️ careful in team repos)
git push -f origin main
```

### 9. Required Environment Variables

| Variable | Description | Example |
|----------|-------------|---------|
| `SERVER_PORT` | API port | `8080` |
| `DB_URL` | PostgreSQL URL | `jdbc:postgresql://localhost:5432/afico` |
| `DB_USERNAME` | DB user | `afico_user` |
| `DB_PASSWORD` | DB password | `secure_pass_123` |
| `JWT_SECRET` | JWT signing key (min 32 chars) | `your-super-secure-jwt-secret-key-min-32-characters-for-production` |
| `JWT_EXPIRATION_MS` | Token lifetime (ms) | `900000` |
| `CORS_ALLOWED_ORIGINS` | Allowed frontend URLs | `http://localhost:3000,http://localhost:3001` |

### 10. Verification Checklist

Before committing code:
- [ ] No hardcoded passwords or API keys
- [ ] No `.env` file in staging area
- [ ] No private keys in code
- [ ] All secrets use `${VAR_NAME}` syntax
- [ ] `.env.example` has only placeholders
- [ ] Pre-commit hook passed

---

## Questions?

For security concerns, contact: security@example.com

Last updated: 2026-01-19
