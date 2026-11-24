package ca.vinaitsolution.telesoin.domain.donnees;

/**
 * Lit une clé publique reçue en texte et en rend ce que la plateforme en retient.
 *
 * <p>Contrat de toute implantation : {@link ClePubliqueIllisible} pour un texte qui n'est pas une clé publique
 * utilisable pour chiffrer, {@link CleTropFaible} pour une clé lisible mais trop faible; jamais de clé partielle.
 */
public interface LecteurDeClePublique {

    CleDuDestinataire lire(String armure);
}
