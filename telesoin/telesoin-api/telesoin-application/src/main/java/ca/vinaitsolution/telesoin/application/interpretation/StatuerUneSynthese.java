package ca.vinaitsolution.telesoin.application.interpretation;

import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.interpretation.RevueProfessionnelle;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.util.UUID;

/**
 * Revue professionnelle d'une synthèse : la valider, la corriger ou l'écarter.
 *
 * <p>C'est l'acte qui fait entrer — ou non — une lecture automatique dans le dossier. Il est réservé
 * à qui soigne : le pilotage clinique lit les synthèses pour juger de l'outil, il ne statue pas sur
 * la situation d'un usager qu'il ne suit pas.
 *
 * <p>Écarter est un résultat aussi utile que valider. Une synthèse écartée demeure au dossier, avec
 * son motif : c'est la seule matière qui permettra, dans six mois, de dire si l'aide égare et sur
 * quoi — un rejet effacé ne laisse qu'une impression.
 *
 * <p><strong>Portée</strong> (FONC-T01). À portée d'équipe, seules se statuent les synthèses d'un
 * usager qu'une équipe active de la personne suit — celles que lui montre la file.
 */
public class StatuerUneSynthese {

    private static final String STATUER = "telesurveillance.interpretations.statuer";

    private final DepotSyntheses depotSyntheses;
    private final PorteeDuDossier portee;
    private final Clock horloge;

    public StatuerUneSynthese(DepotSyntheses depotSyntheses, PorteeDuDossier portee, Clock horloge) {
        this.depotSyntheses = depotSyntheses;
        this.portee = portee;
        this.horloge = horloge;
    }

    public record Commande(UUID synthese, RevueProfessionnelle.Statut statut, String commentaire) {
    }

    @Journalise(ActeJournalise.STATUER_SYNTHESE)
    public SyntheseClinique executer(ContexteAutorisation contexte, Commande commande) {
        contexte.exigerPermission("telesurveillance.interpretations.statuer", Role.ROLE_TS_INTERVENANT);

        SyntheseClinique synthese = depotSyntheses.parIdentifiant(contexte, commande.synthese())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.interpretation.synthese-introuvable",
                        "Synthèse introuvable."));
        contexte.exigerMemeEtablissement(synthese.etablissement());
        portee.exiger(contexte, STATUER, synthese.usager());

        SyntheseClinique statuee = synthese.statuer(new RevueProfessionnelle(
                contexte.identifiantUtilisateur(), commande.statut(), commande.commentaire(),
                horloge.instant()));
        depotSyntheses.statuer(statuee);
        return statuee;
    }
}
