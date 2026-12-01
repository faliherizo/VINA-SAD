package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Une vue de rapport enregistrée (critère 11.2 du Devis, ADR-0034) : le rapport, sa période glissante, le
 * territoire, les filtres et le tri qu'une personne veut retrouver, sous un nom.
 *
 * <p>La vue ne garde <strong>aucun résultat</strong>. Elle se rejoue : le rapport est recalculé à
 * l'ouverture, par la personne qui l'ouvre et sous ses droits (AD-26). Une vue partagée ne peut donc
 * jamais montrer plus que ce que son lecteur verrait en composant les mêmes paramètres lui-même.
 *
 * <p>La période est un nombre de jours, non des dates : une vue « 30 derniers jours » enregistrée en mars
 * doit encore dire « 30 derniers jours » en juin.
 *
 * <p>Elle appartient à son auteur, seul à la modifier ou à la supprimer; le partage la montre, il ne la
 * cède pas.
 */
public record VueEnregistree(UUID identifiant, IdentifiantEtablissement etablissement, String proprietaire,
                             Parametres parametres, Partage partage, Instant creeeA, Instant modifieeA) {

    /** Bornes de {@link PortefeuilleRapport} : au-delà de 460 jours, le rapport serait refusé. */
    public static final int JOURS_AU_PLUS = 460;

    /**
     * Ce que la vue rejoue.
     *
     * @param codeTerritoire territoire retenu, {@code null} pour tout l'établissement
     */
    public record Parametres(String nom, TypeRapport type, int periodeJours, String codeTerritoire,
                             AffichageDuRapport affichage) {

        public Parametres {
            if (nom == null || nom.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.rapport.vue-enregistree-porte-nom",
                        "Une vue enregistrée porte un nom.");
            }
            nom = nom.strip();
            if (nom.length() > 120) {
                throw new RegleMetierViolee("refus.domaine.rapport.nom-vue-depasse-120-caracteres",
                        "Le nom d'une vue ne dépasse pas 120 caractères.");
            }
            if (type == null) {
                throw new RegleMetierViolee("refus.domaine.rapport.vue-enregistree-designe-rapport",
                        "Une vue enregistrée désigne un rapport.");
            }
            if (periodeJours < 1 || periodeJours > JOURS_AU_PLUS) {
                throw new RegleMetierViolee("refus.domaine.rapport.periode-vue-va-1-460-jours",
                        "La période d'une vue va de 1 à 460 jours.");
            }
            codeTerritoire = codeTerritoire == null || codeTerritoire.isBlank() ? null
                    : codeTerritoire.strip().toUpperCase();
            affichage = (affichage == null ? AffichageDuRapport.brut() : affichage).pour(type);
        }

        /** Le portefeuille que cette vue rejoue, à l'instant donné. */
        public PortefeuilleRapport portefeuille(Instant maintenant) {
            PortefeuilleRapport glissant = PortefeuilleRapport.derniersJours(periodeJours, maintenant);
            return new PortefeuilleRapport(glissant.debut(), glissant.fin(), codeTerritoire, null);
        }
    }

    /**
     * À qui la vue est montrée.
     *
     * @param equipe équipe destinataire, présente si et seulement si la portée est {@link PorteeDuPartage#EQUIPE}
     */
    public record Partage(PorteeDuPartage portee, IdentifiantEquipe equipe) {

        public Partage {
            portee = portee == null ? PorteeDuPartage.PERSONNELLE : portee;
            if ((portee == PorteeDuPartage.EQUIPE) != (equipe != null)) {
                throw new RegleMetierViolee("refus.domaine.rapport.vue-partage-equipe-nommant-seulement-alors",
                        "Une vue se partage à une équipe en la nommant, et seulement alors.");
            }
        }

        public static Partage personnel() {
            return new Partage(PorteeDuPartage.PERSONNELLE, null);
        }

        public boolean estPartage() {
            return portee != PorteeDuPartage.PERSONNELLE;
        }

        public Optional<IdentifiantEquipe> equipeEventuelle() {
            return Optional.ofNullable(equipe);
        }
    }

    public VueEnregistree {
        if (identifiant == null || etablissement == null || proprietaire == null || proprietaire.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.rapport.vue-enregistree-porte-identifiant-etablissement-auteur",
                    "Une vue enregistrée porte son identifiant, son établissement et son auteur.");
        }
        if (parametres == null) {
            throw new RegleMetierViolee("refus.domaine.rapport.vue-enregistree-porte-parametres",
                    "Une vue enregistrée porte ses paramètres.");
        }
        partage = partage == null ? Partage.personnel() : partage;
        if (creeeA == null || modifieeA == null || modifieeA.isBefore(creeeA)) {
            throw new RegleMetierViolee("refus.domaine.rapport.vue-datee-creation-puis-derniere-modification",
                    "Une vue est datée de sa création, puis de sa dernière modification.");
        }
    }

    /** Une vue nouvelle, créée et modifiée au même instant. */
    public static VueEnregistree nouvelle(UUID identifiant, IdentifiantEtablissement etablissement,
                                          String proprietaire, Parametres parametres, Partage partage,
                                          Instant maintenant) {
        return new VueEnregistree(identifiant, etablissement, proprietaire, parametres, partage, maintenant, maintenant);
    }

    public boolean appartientA(String utilisateur) {
        return proprietaire.equals(utilisateur);
    }

    /**
     * Vrai si cette personne voit la vue : son auteur toujours; tout l'établissement si elle y est
     * partagée; les membres de l'équipe nommée, si cette équipe est l'une de leurs équipes actives.
     */
    public boolean estVisiblePar(String utilisateur, Set<IdentifiantEquipe> equipesActives) {
        return appartientA(utilisateur) || switch (partage.portee()) {
            case ETABLISSEMENT -> true;
            case EQUIPE -> equipesActives.contains(partage.equipe());
            case PERSONNELLE -> false;
        };
    }

    /** La même vue, aux paramètres et au partage remplacés par son auteur. */
    public VueEnregistree modifier(String auteur, Parametres nouveaux, Partage nouveauPartage, Instant maintenant) {
        if (!appartientA(auteur)) {
            throw new RegleMetierViolee("refus.domaine.rapport.seule-personne-qui-enregistre-vue-modifie",
                    "Seule la personne qui a enregistré une vue la modifie.");
        }
        return new VueEnregistree(identifiant, etablissement, proprietaire, nouveaux, nouveauPartage, creeeA,
                maintenant.isBefore(creeeA) ? creeeA : maintenant);
    }
}
