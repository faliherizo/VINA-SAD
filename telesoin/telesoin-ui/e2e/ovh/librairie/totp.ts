import { createHmac } from 'node:crypto';

import { Page } from '@playwright/test';

// ---------------------------------------------------------------------------------------------------------------
// TOTP (RFC 6238 : HMAC-SHA1, 6 chiffres, pas de 30 s), à partir de la clé base32 que lit l'application du téléphone.
// ---------------------------------------------------------------------------------------------------------------

function octetsBase32(texte: string): Buffer {
  const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
  let bits = '';
  for (const lettre of texte.replace(/[\s=]/g, '').toUpperCase()) {
    const rang = alphabet.indexOf(lettre);
    if (rang < 0) throw new Error('Clé TOTP : caractère hors de l’alphabet base32.');
    bits += rang.toString(2).padStart(5, '0');
  }
  const octets: number[] = [];
  for (let debut = 0; debut + 8 <= bits.length; debut += 8) octets.push(parseInt(bits.slice(debut, debut + 8), 2));
  return Buffer.from(octets);
}

function codeTotp(cle: string, pas: number): string {
  const compteur = Buffer.alloc(8);
  compteur.writeBigUInt64BE(BigInt(pas));
  const empreinte = createHmac('sha1', octetsBase32(cle)).update(compteur).digest();
  const decalage = empreinte[empreinte.length - 1] & 0xf;
  const nombre = ((empreinte[decalage] & 0x7f) << 24) | (empreinte[decalage + 1] << 16)
    | (empreinte[decalage + 2] << 8) | empreinte[decalage + 3];
  return String(nombre % 1_000_000).padStart(6, '0');
}

/** Un code ne sert qu'une fois par compte (« otpPolicyCodeReusable » à faux) : on attend au besoin le pas suivant. */
const pasEmployes = new Map<string, number>();

export async function codeFrais(page: Pick<Page, 'waitForTimeout'>, compte: string, cle: string): Promise<string> {
  let pas = Math.floor(Date.now() / 30_000);
  if (pasEmployes.get(compte) === pas || Date.now() % 30_000 > 27_000) {
    await page.waitForTimeout(30_000 - (Date.now() % 30_000) + 500);
    pas = Math.floor(Date.now() / 30_000);
  }
  pasEmployes.set(compte, pas);
  return codeTotp(cle, pas);
}
