/**
 * L'application installée se nomme, pour recevoir un témoin de session daté (ADR-0274).
 *
 * <p>iOS efface à la fermeture de l'application tout témoin sans durée de vie : la personne devrait se reconnecter à
 * chaque ouverture. Le web d'Expo, lui, reste un navigateur, et n'annonce rien.
 */
export function enTeteDuClient(appareil: { readonly product?: string } | undefined): Record<string, string> {
  return appareil?.product === 'ReactNative' ? { 'X-Telesoin-Client': 'application-installee' } : {};
}
