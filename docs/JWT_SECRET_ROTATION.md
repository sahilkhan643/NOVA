# JWT signing key setup and rotation

Set `JWT_SECRET` in the backend's private environment. Use at least 32 random bytes, for example by generating a value with `openssl rand -base64 48` and storing it directly in your secret manager. Do not commit the value or print it in logs.

Cloud and other non-local profiles refuse to start without a valid configured key. An explicitly local profile with local database mode may start with an ephemeral random key when no key is supplied. Sessions signed with that key expire when the process restarts. Set a private local key if sessions must survive restarts.

To rotate a deployed key, schedule a maintenance window and update the secret for every API instance together. Restart the instances and require users to sign in again. Existing access tokens signed with the old key will be rejected. Review refresh-token policy separately because refresh tokens are stored independently and can issue new access tokens. If a key was exposed, revoke affected refresh tokens through an authorized incident procedure and review access logs. The application does not rotate live secrets automatically.
