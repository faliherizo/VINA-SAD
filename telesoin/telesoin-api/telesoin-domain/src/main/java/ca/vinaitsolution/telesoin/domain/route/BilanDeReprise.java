package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Le bilan d'un passage de la reprise des tracés dans un établissement (critère 6.3, ADR-0144), journalisé : qui l'a
 * déclenché, quand, ce qu'il a reconstitué ou laissé, et s'il reste des routes à reprendre.
 */
public record BilanDeReprise(UUID identifiant, IdentifiantEtablissement etablissement, Declencheur declencheur,
                             String par, Instant debut, Instant fin, Statut statut, Compte compte) {

    /** Qui a lancé le passage. */
    public enum Declencheur {
        /** Une personne qui détient la permission de reprise. */
        EXPLOITATION,
        /** L'ordonnanceur, à chaque passage planifié. */
        ORDONNANCEUR
    }

    /** Où en est la reprise après ce passage. */
    public enum Statut {
        /** Aucun service d'itinéraires n'est configuré : rien n'a été fait. */
        MOTEUR_ABSENT,
        /** Le service d'itinéraires a cessé de répondre : le passage s'est arrêté, il reprendra au suivant. */
        MOTEUR_EN_DEFAUT,
        /** Le lot était plein : d'autres routes restent à reprendre. */
        A_POURSUIVRE,
        /** Plus aucune route n'attend son tracé. */
        TERMINEE
    }

    /** Les routes du passage, par issue. */
    public record Compte(int reconstituees, int sansChemin, int lieuxInconnus) {

        public static final Compte AUCUNE = new Compte(0, 0, 0);

        public Compte {
            if (reconstituees < 0 || sansChemin < 0 || lieuxInconnus < 0) {
                throw new RegleMetierViolee("refus.domaine.route.compte-de-reprise-positif",
                        "Un bilan de reprise compte des routes, jamais moins de zéro.");
            }
        }

        /** Le compte, avec une route de plus de cette issue. */
        public Compte plus(ReconstitutionDeTrace.Issue issue) {
            return switch (issue) {
                case RECONSTITUE -> new Compte(reconstituees + 1, sansChemin, lieuxInconnus);
                case SANS_CHEMIN -> new Compte(reconstituees, sansChemin + 1, lieuxInconnus);
                case LIEUX_INCONNUS -> new Compte(reconstituees, sansChemin, lieuxInconnus + 1);
            };
        }

        public int examinees() {
            return reconstituees + sansChemin + lieuxInconnus;
        }
    }

    public BilanDeReprise {
        if (identifiant == null || etablissement == null || declencheur == null || par == null || par.isBlank()
                || debut == null || fin == null || statut == null || compte == null) {
            throw new RegleMetierViolee("refus.domaine.route.bilan-de-reprise-complet",
                    "Un bilan de reprise porte son établissement, son déclencheur, son auteur, ses instants, son statut "
                            + "et son compte.");
        }
        if (fin.isBefore(debut)) {
            throw new RegleMetierViolee("refus.domaine.route.bilan-de-reprise-finit-apres-debut",
                    "Un passage de reprise ne finit pas avant d'avoir commencé.");
        }
        if (statut == Statut.MOTEUR_ABSENT && compte.examinees() > 0) {
            throw new RegleMetierViolee("refus.domaine.route.sans-moteur-aucune-route-reprise",
                    "Sans service d'itinéraires, aucune route n'est reprise.");
        }
    }

    /** Le passage qui n'a rien fait, faute de service d'itinéraires configuré. */
    public static BilanDeReprise sansMoteur(Passage passage) {
        return new BilanDeReprise(passage.identifiant(), passage.etablissement(), passage.declencheur(),
                passage.par(), passage.debut(), passage.debut(), Statut.MOTEUR_ABSENT, Compte.AUCUNE);
    }

    /**
     * Le passage conclu : arrêté si le moteur a cessé de répondre; sinon à poursuivre si le lot était plein — d'autres
     * routes peuvent attendre —, terminé s'il ne l'était pas.
     */
    public static BilanDeReprise conclure(Passage passage, Instant fin, Compte compte, TailleDeLot lot,
                                          boolean moteurEnDefaut) {
        Statut statut = moteurEnDefaut ? Statut.MOTEUR_EN_DEFAUT
                : compte.examinees() >= lot.valeur() ? Statut.A_POURSUIVRE : Statut.TERMINEE;
        return new BilanDeReprise(passage.identifiant(), passage.etablissement(), passage.declencheur(),
                passage.par(), passage.debut(), fin, statut, compte);
    }

    /** Un passage qui commence : son identifiant, son établissement, son déclencheur, son auteur et son début. */
    public record Passage(UUID identifiant, IdentifiantEtablissement etablissement, Declencheur declencheur, String par,
                          Instant debut) {
    }
}
