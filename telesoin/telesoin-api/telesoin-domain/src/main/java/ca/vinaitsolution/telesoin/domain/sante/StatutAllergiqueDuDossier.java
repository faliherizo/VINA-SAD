package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * État du volet allergique du dossier : documenté, ou non.
 *
 * <p>Il existe pour une seule raison, et elle est clinique : <strong>une liste vide ne dit pas si la
 * personne n'a aucune allergie ou si personne ne le lui a demandé</strong>. Ce sont deux situations
 * opposées — la première autorise, la seconde impose de vérifier — et le socle existant les
 * confondait, son champ de texte étant vide dans les deux cas.
 *
 * <p>Déclarer « aucune allergie connue » est donc un acte, daté et imputable, au même titre que
 * consigner une allergie.
 */
public record StatutAllergiqueDuDossier(
        IdentifiantUsager usager,
        IdentifiantEtablissement etablissement,
        Etat etat,
        Instant declareA,
        String declarePar) {

    public StatutAllergiqueDuDossier {
        Objects.requireNonNull(usager, "L'usager est obligatoire.");
        Objects.requireNonNull(etablissement, "L'établissement est obligatoire.");
        if (etat == null) {
            throw new RegleMetierViolee("refus.domaine.sante.etat-volet-allergique-obligatoire",
                    "L'état du volet allergique est obligatoire.");
        }
        if (etat != Etat.NON_DOCUMENTE) {
            if (declareA == null) {
                throw new RegleMetierViolee("refus.domaine.sante.declaration-porte-sa-date",
                        "Une déclaration porte sa date.");
            }
            if (declarePar == null || declarePar.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.sante.declaration-toujours-imputable",
                        "Une déclaration est toujours imputable.");
            }
            declarePar = declarePar.strip();
        } else {
            declarePar = null;
            declareA = null;
        }
    }

    public enum Etat {
        /** Personne n'a encore posé la question. */
        NON_DOCUMENTE("Allergies non documentées"),
        /** La question a été posée : la personne ne se connaît aucune allergie. */
        AUCUNE_CONNUE("Aucune allergie connue"),
        /** Au moins une allergie est consignée. */
        DOCUMENTE("Allergies documentées");

        private final String libelle;

        Etat(String libelle) {
            this.libelle = libelle;
        }

        public String libelle() {
            return libelle;
        }
    }

    /** État d'un dossier neuf : la question n'a pas été posée, et l'écran doit le dire. */
    public static StatutAllergiqueDuDossier nonDocumente(IdentifiantUsager usager,
                                                         IdentifiantEtablissement etablissement) {
        return new StatutAllergiqueDuDossier(usager, etablissement, Etat.NON_DOCUMENTE, null, null);
    }

    public static StatutAllergiqueDuDossier aucuneConnue(IdentifiantUsager usager,
                                                         IdentifiantEtablissement etablissement,
                                                         String auteur, Instant maintenant) {
        return new StatutAllergiqueDuDossier(usager, etablissement, Etat.AUCUNE_CONNUE, maintenant,
                auteur);
    }

    /**
     * Passage à « documenté ».
     *
     * <p>Automatique dès qu'une allergie est consignée : demander en plus à l'intervenante de
     * changer l'état ferait dépendre l'exactitude du dossier d'un geste qu'elle oubliera.
     */
    public StatutAllergiqueDuDossier avecUneAllergieConsignee(String auteur, Instant maintenant) {
        return new StatutAllergiqueDuDossier(usager, etablissement, Etat.DOCUMENTE, maintenant,
                auteur);
    }

    public boolean laQuestionAEtePosee() {
        return etat != Etat.NON_DOCUMENTE;
    }

    public Optional<Instant> declareEventuellementA() {
        return Optional.ofNullable(declareA);
    }
}
