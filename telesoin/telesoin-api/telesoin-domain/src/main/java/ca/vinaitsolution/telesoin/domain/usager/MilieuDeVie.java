package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Où vit l'usager, à compter d'un jour (addenda 1, Q15; critères 3.2, 5.2 et 8.3; ADR-0172) : à domicile, en RPA,
 * en RI, en RTF, en CHSLD ou ailleurs — un type de la liste de l'établissement —, éventuellement chez une ressource
 * inscrite au répertoire des partenaires, à une adresse.
 *
 * <p>Un milieu de vie ne se réécrit pas : un déménagement, une admission en ressource ou une correction se
 * <em>déclarent</em>, chacun depuis son jour. L'historique dit ainsi depuis quand l'usager vit où, et la
 * planification lit, au jour d'une intervention, l'adresse où l'on se rend (voir {@link HistoriqueDesMilieuxDeVie}).
 *
 * <p>L'adresse est celle où l'on intervient, figée dans la déclaration : une ressource qui déménage ensuite ne change
 * pas après coup le lieu où l'usager vivait.
 *
 * @param depuis le premier jour où l'usager vit dans ce milieu
 */
public record MilieuDeVie(UUID identifiant, IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                          Lieu lieu, LocalDate depuis, Declaration declaration) {

    static final int ADRESSE_MAXIMALE = 300;
    static final int PRECISION_MAXIMALE = 200;
    static final int AUTEUR_MAXIMAL = 128;

    /**
     * Le milieu lui-même.
     *
     * @param type      le type de milieu (référentiel {@code milieu-de-vie})
     * @param ressource la ressource du répertoire des partenaires qui héberge l'usager, s'il y en a une
     * @param precision ce que le type ne dit pas : nom d'une résidence hors répertoire, numéro de chambre…
     * @param adresse   l'adresse où l'on intervient
     */
    public record Lieu(IdentifiantValeur type, Optional<UUID> ressource, Optional<String> precision, String adresse) {

        public Lieu {
            if (type == null) {
                throw new RegleMetierViolee("refus.domaine.usager.milieu-de-vie-precise-son-type",
                        "Un milieu de vie précise son type : domicile, RPA, RI, RTF…");
            }
            ressource = ressource == null ? Optional.empty() : ressource;
            precision = precision(precision == null ? Optional.empty() : precision);
            adresse = adresse(adresse);
        }

        private static Optional<String> precision(Optional<String> saisie) {
            Optional<String> propre = saisie.map(String::strip).filter(texte -> !texte.isEmpty());
            if (propre.filter(texte -> texte.length() > PRECISION_MAXIMALE).isPresent()) {
                throw new RegleMetierViolee("refus.domaine.usager.precision-milieu-de-vie-trop-longue",
                        "La précision du milieu de vie tient en 200 caractères.");
            }
            return propre;
        }

        private static String adresse(String saisie) {
            if (saisie == null || saisie.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.usager.milieu-de-vie-a-une-adresse",
                        "Un milieu de vie a une adresse : celle où l'on intervient.");
            }
            String propre = saisie.strip();
            if (propre.length() > ADRESSE_MAXIMALE) {
                throw new RegleMetierViolee("refus.domaine.usager.adresse-milieu-de-vie-trop-longue",
                        "L'adresse du milieu de vie tient en 300 caractères.");
            }
            return propre;
        }
    }

    /** Qui a déclaré ce milieu, et quand. */
    public record Declaration(String par, Instant le) {

        public Declaration {
            if (par == null || par.isBlank() || par.length() > AUTEUR_MAXIMAL || le == null) {
                throw new RegleMetierViolee("refus.domaine.usager.declaration-milieu-de-vie-auteur-instant",
                        "Une déclaration de milieu de vie nomme son auteur et son instant.");
            }
        }
    }

    public MilieuDeVie {
        if (identifiant == null || usager == null || etablissement == null || lieu == null || declaration == null) {
            throw new RegleMetierViolee("refus.domaine.usager.milieu-de-vie-nomme-son-usager-son-etablissement",
                    "Un milieu de vie nomme son usager, son établissement, son lieu et sa déclaration.");
        }
        if (depuis == null) {
            throw new RegleMetierViolee("refus.domaine.usager.milieu-de-vie-dit-depuis-quand",
                    "Un milieu de vie dit depuis quel jour l'usager y vit.");
        }
    }

    /** Vrai si cette déclaration et l'autre valent à partir du même jour : la plus récente corrige l'autre. */
    boolean memeJourQue(MilieuDeVie autre) {
        return depuis.equals(autre.depuis);
    }
}
