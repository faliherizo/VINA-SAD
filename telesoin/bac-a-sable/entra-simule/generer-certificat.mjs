// Génère, AU MOMENT DE L'ESSAI, la paire clé privée + certificat X.509 auto-signé du client « telesoin-certificat »
// (authentification par private_key_jwt, US-629). Rien de ceci n'est versionné : le dossier certificats/ est ignoré.
//
// node:crypto sait lire un certificat (X509Certificate) mais pas en fabriquer : la création passe par openssl, présent
// sur macOS et dans l'image node:22-alpine après « apk add openssl ».
//
//   node generer-certificat.mjs [dossier]   → <dossier>/client.cle.pem, client.cert.pem, client.pem (clé + certificat)
//
// client.pem est la forme que Télésoin lit (référence env:TELESOIN_OIDC_ENTRA_SIMULE_CERT) — la même que le secret PEM
// d'un certificat Azure Key Vault à politique « application/x-pem-file ».

import { execFileSync } from 'node:child_process';
import { mkdirSync, readFileSync, writeFileSync, existsSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

export function genererCertificat(dossier = join(dirname(fileURLToPath(import.meta.url)), 'certificats'), { jours = 365, nom = 'telesoin-certificat' } = {}) {
  mkdirSync(dossier, { recursive: true });
  const cle = join(dossier, 'client.cle.pem');
  const certificat = join(dossier, 'client.cert.pem');
  execFileSync('openssl', ['req', '-x509', '-newkey', 'rsa:2048', '-nodes', '-sha256', '-days', String(jours),
    '-subj', `/CN=${nom}/O=VINA IT Solution (bac a sable)`, '-keyout', cle, '-out', certificat], { stdio: 'ignore' });
  const regroupe = join(dossier, 'client.pem');
  writeFileSync(regroupe, readFileSync(cle, 'utf8') + readFileSync(certificat, 'utf8'), { mode: 0o600 });
  return { cle, certificat, regroupe };
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const dossier = process.argv[2] ? resolve(process.argv[2]) : undefined;
  const { regroupe } = genererCertificat(dossier);
  console.log(`Clé et certificat d'essai écrits dans ${regroupe}${existsSync(regroupe) ? '' : ' (échec)'}`);
}
