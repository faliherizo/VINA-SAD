package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Clé publique OpenPGP du destinataire de l'organisme, pour laquelle l'archive exportée est chiffrée (Devis 20.2,
 * 22.1; ADR-0083).
 *
 * <p>Une clé trop faible ne peut pas exister : le refus est dans le constructeur, et non dans l'écran qui la reçoit,
 * pour qu'aucun chemin — saisie, relecture, migration — n'en fasse chiffrer un paquet.
 *
 * @param empreinte  empreinte de la clé principale, celle que l'organisme reconnaît
 * @param algorithme famille de la sous-clé qui chiffre
 * @param bits       taille de la sous-clé qui chiffre
 * @param armure     la clé publique telle que reçue, en armure ASCII, relue à chaque export
 */
public record CleDuDestinataire(EmpreinteDeCle empreinte, AlgorithmeDeLaCle algorithme, int bits, String armure) {

    public CleDuDestinataire {
        if (empreinte == null || algorithme == null || armure == null || armure.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.donnees.cle-destinataire-porte-empreinte-algorithme-texte",
                    "Une clé du destinataire porte son empreinte, son algorithme et son texte.");
        }
        if (!algorithme.estRetenu()) {
            throw new CleTropFaible("Algorithme de chiffrement non retenu : fournissez une clé RSA d'au moins "
                    + AlgorithmeDeLaCle.RSA.minimumDeBits() + " bits ou une clé à courbe elliptique (ECDH) d'au moins "
                    + AlgorithmeDeLaCle.ECDH.minimumDeBits() + " bits.");
        }
        if (bits < algorithme.minimumDeBits()) {
            throw new CleTropFaible("Clé trop faible : %s de %d bits; il en faut au moins %d."
                    .formatted(algorithme, bits, algorithme.minimumDeBits()));
        }
    }

    @Override
    public String toString() {
        return "%s %d bits, empreinte %s".formatted(algorithme, bits, empreinte);
    }
}
