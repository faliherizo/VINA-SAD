package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Objects;
import java.util.Optional;

/**
 * La forme que prendra l'archive, annoncée avant son premier octet : chiffrée pour la clé du destinataire en
 * vigueur, ou en clair s'il n'y en a pas (ADR-0083).
 *
 * <p>Elle est arrêtée avant l'écriture parce que le nom et le type du fichier partent avec la réponse, avant le
 * contenu : une clé enregistrée entre les deux donnerait un fichier chiffré nommé comme une archive en clair.
 *
 * @param destinataire empreinte de la clé pour laquelle l'archive est chiffrée; nulle pour une archive en clair
 */
public record FormeDeLArchive(EmpreinteDeCle destinataire) {

    private static final FormeDeLArchive EN_CLAIR = new FormeDeLArchive(null);

    public static FormeDeLArchive enClair() {
        return EN_CLAIR;
    }

    public static FormeDeLArchive de(Optional<CleEnregistree> cle) {
        return cle.map(enregistree -> new FormeDeLArchive(enregistree.cle().empreinte())).orElse(EN_CLAIR);
    }

    public boolean estChiffree() {
        return destinataire != null;
    }

    public Optional<EmpreinteDeCle> destinataireEventuel() {
        return Optional.ofNullable(destinataire);
    }

    /** Refuse d'écrire une archive d'une autre forme que celle annoncée. */
    public void exigerLaMemeQue(FormeDeLArchive annoncee) {
        if (!Objects.equals(destinataire, annoncee.destinataire)) {
            throw new RegleMetierViolee("refus.domaine.donnees.cle-destinataire-change-pendant-preparation-export-relancez",
                    "La clé du destinataire a changé pendant la préparation de l'export; "
                    + "relancez-le.");
        }
    }
}
