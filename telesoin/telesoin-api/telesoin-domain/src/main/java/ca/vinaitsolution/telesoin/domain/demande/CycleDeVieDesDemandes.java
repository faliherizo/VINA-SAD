package ca.vinaitsolution.telesoin.domain.demande;

import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.ObjetACycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Ce que les demandes de services acceptent d'un cycle de vie configuré (critère 2.2, DYN-08,
 * ADR-0029).
 *
 * <p>Le cycle par défaut couvre les gestes que nomme le Devis : prendre en charge, suspendre,
 * reprendre, refuser, fermer, rouvrir — et annuler une demande saisie à tort. Chaque geste qui écarte
 * ou interrompt une demande exige un motif. L'établissement compose le sien à l'écran des cycles de vie
 * sans livraison, dans les natures déclarées ici.
 */
public final class CycleDeVieDesDemandes {

    public static final String OBJET = "demande";
    public static final String PERMISSION = "demandes.demandes.traiter";

    private static final String RECUE = "RECUE";
    private static final String EN_TRAITEMENT = "EN_TRAITEMENT";
    private static final String SUSPENDUE = "SUSPENDUE";
    private static final String FERMEE = "FERMEE";
    private static final String REFUSEE = "REFUSEE";

    private static final DefinitionDeCycleDeVie.Contenu PAR_DEFAUT = new DefinitionDeCycleDeVie.Contenu(RECUE,
            List.of(new EtatDuCycle(RECUE, "Reçue", NatureDeDemande.NOUVELLE.name()),
                    new EtatDuCycle(EN_TRAITEMENT, "Prise en charge", NatureDeDemande.EN_COURS.name()),
                    new EtatDuCycle(SUSPENDUE, "Suspendue", NatureDeDemande.EN_ATTENTE.name()),
                    new EtatDuCycle(FERMEE, "Fermée", NatureDeDemande.FERMEE.name()),
                    new EtatDuCycle(REFUSEE, "Refusée", NatureDeDemande.REFUSEE.name()),
                    new EtatDuCycle("ANNULEE", "Annulée", NatureDeDemande.ANNULEE.name())),
            List.of(transition("PRENDRE_EN_CHARGE", "Prendre en charge", RECUE, EN_TRAITEMENT, false),
                    transition("SUSPENDRE", "Suspendre", RECUE, SUSPENDUE, true),
                    transition("SUSPENDRE", "Suspendre", EN_TRAITEMENT, SUSPENDUE, true),
                    transition("REPRENDRE", "Reprendre", SUSPENDUE, EN_TRAITEMENT, false),
                    transition("REFUSER", "Refuser", RECUE, REFUSEE, true),
                    transition("REFUSER", "Refuser", SUSPENDUE, REFUSEE, true),
                    transition("FERMER", "Fermer", EN_TRAITEMENT, FERMEE, true),
                    transition("FERMER", "Fermer", SUSPENDUE, FERMEE, true),
                    transition("ROUVRIR", "Rouvrir", FERMEE, EN_TRAITEMENT, true),
                    transition("ROUVRIR", "Rouvrir", REFUSEE, RECUE, true),
                    transition("ANNULER", "Annuler (saisie en double ou par erreur)", RECUE, "ANNULEE", true)));

    public static final ObjetACycleDeVie DECLARATION = new ObjetACycleDeVie(OBJET,
            Arrays.stream(NatureDeDemande.values()).map(Enum::name).collect(Collectors.toSet()),
            Set.of(NatureDeDemande.ANNULEE.name()), NatureDeDemande.NOUVELLE.name(), PAR_DEFAUT);

    private CycleDeVieDesDemandes() {
    }

    private static TransitionDuCycle transition(String code, String libelle, String de, String vers,
                                                boolean motifExige) {
        return new TransitionDuCycle(code, libelle, de, vers, PERMISSION, motifExige);
    }
}
