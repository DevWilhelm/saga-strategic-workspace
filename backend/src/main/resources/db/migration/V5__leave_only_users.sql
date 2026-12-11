-- Leave-only users (SPEC.md, section 10). Every existing user keeps CRM access.
ALTER TABLE users ADD COLUMN crm_access boolean DEFAULT true NOT NULL;
