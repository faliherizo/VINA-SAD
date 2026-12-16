import { AddressInfo, Server, connect, createServer } from 'node:net';

/**
 * Le pont entre le téléphone filmé et la pile de tournage, qui se joint en HTTP sur ce poste. Le serveur marque ses
 * témoins « Secure » : Chrome les accepte pour « localhost », Android les refuse, à raison. Le relais leur ôte cette
 * marque, octet pour octet, pour ce seul téléphone; en service, l'application joint le serveur en HTTPS.
 */

const MARQUE = Buffer.from('; Secure');
/** De même longueur, et inconnue des lecteurs de témoins : ils l'ignorent, et le corps ne change pas de taille. */
const SANS_EFFET = Buffer.from('; xecure');

export function sansLaMarqueSecure(octets: Buffer): Buffer {
  for (let rang = octets.indexOf(MARQUE); rang >= 0; rang = octets.indexOf(MARQUE, rang + MARQUE.length)) SANS_EFFET.copy(octets, rang);
  return octets;
}

/** Démarre le relais sur un port libre du poste. */
export async function ouvrirLeRelais(adresseDeLaPile: string): Promise<{ readonly port: number; readonly fermer: () => void }> {
  const { hostname, port } = new URL(adresseDeLaPile);
  const relais: Server = createServer((telephone) => {
    const pile = connect(Number(port || 80), hostname);
    telephone.pipe(pile);
    pile.on('data', (octets: Buffer) => telephone.write(sansLaMarqueSecure(octets)));
    pile.on('end', () => telephone.end());
    for (const [un, autre] of [[telephone, pile], [pile, telephone]] as const) un.on('error', () => autre.destroy());
    telephone.on('close', () => pile.destroy());
  });
  await new Promise<void>((pret) => relais.listen(0, '127.0.0.1', pret));
  return { port: (relais.address() as AddressInfo).port, fermer: () => relais.close() };
}
