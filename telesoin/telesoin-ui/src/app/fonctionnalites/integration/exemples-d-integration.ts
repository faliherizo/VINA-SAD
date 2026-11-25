/** Les appels d'API montrés en exemple : du code, identique dans toutes les langues (ADR-0108). */

export const EXEMPLE_D_APPAIRAGE = `POST /api/objets-connectes/appairages
Content-Type: application/json
X-XSRF-TOKEN: <{{jeton}}>

{
  "numeroDeSerie": "OXY-4417-002931",
  "codeModele": "NONIN-3230",
  "usager": "11111111-1111-4111-8111-111111111111"
}`;

export const EXEMPLE_DE_TRAME = `POST /api/objets-connectes/trames
Content-Type: application/json

{
  "numeroDeSerie": "OXY-4417-002931",
  "codeModele": "NONIN-3230",
  "chargeHexadecimale": "0217A4015F",
  "champs": { "batterie": "84" },
  "recueA": "2026-08-20T14:31:07Z"
}`;

export const EXEMPLE_DE_LOT = `POST /api/ingestion/mesures
Content-Type: application/json

[
  {
    "usager": "11111111-1111-4111-8111-111111111111",
    "parametre": "SATURATION_OXYGENE",
    "valeur": 94,
    "priseA": "2026-08-20T13:05:00Z",
    "numeroSerieAppareil": "OXY-4417-002931",
    "modeCollecte": "AUTOMATIQUE"
  }
]`;

/** La commande qui vérifie, depuis la passerelle, que le serveur répond. */
export function commandeDeVerification(hote: string): string {
  return (
    `curl -sS -o /dev/null -w '%{http_code}\\n' \\\n` +
    `  https://${hote}/api/objets-connectes/trames \\\n` +
    `  -X POST -H 'Content-Type: application/json' -d '[]'`
  );
}
