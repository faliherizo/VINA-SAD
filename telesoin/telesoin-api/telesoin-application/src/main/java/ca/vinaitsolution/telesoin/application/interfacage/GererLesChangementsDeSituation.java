package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.planification.SuspendreLesServices;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotChangementsDeSituation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Les changements de situation reçus des systèmes sources, à décider par l'équipe (critère 5.4, ADR-0063) : chacun est
 * une alerte, à portée d'équipe; on suspend les services — la suspension de 5.11, avec son motif et sa période — ou on
 * l'écarte avec un motif. La décision et la suspension s'écrivent ensemble ou pas du tout.
 */
public class GererLesChangementsDeSituation {

    static final String TRAITER = "interfaces.situations.traiter";
    static final int LIMITE = 200;

    private final Sources sources;
    private final Suspension suspension;
    private final Clock horloge;

    /** Les changements, les usagers et leur portée d'équipe, et la transaction qui lie décision et suspension. */
    public record Sources(DepotChangementsDeSituation changements, DepotUsagers usagers,
                          PorteeDAccesAuDossier portee, TransactionUnique transaction) {
    }

    /** La suspension des services de 5.11 (ADR-0044), sous ses propres droits; elle rend son identifiant. */
    @FunctionalInterface
    public interface Suspension {
        UUID suspendre(ContexteAutorisation contexte, UUID usager, SuspendreLesServices.CommandeSuspension commande);
    }

    public GererLesChangementsDeSituation(Sources sources, Suspension suspension, Clock horloge) {
        this.sources = sources;
        this.suspension = suspension;
        this.horloge = horloge;
    }

    /** Un changement de situation tel que l'équipe le voit, décision comprise. */
    public record VueChangement(String identifiant, String usager, String nomUsager, String nature,
                                String libelleNature, boolean proposeUneSuspension, String survenue, String source,
                                String signaleLe, boolean aDecider, String issue, String suspension, String motif,
                                String decidePar, String decideLe, VueAnnulation annulation) {
    }

    /** L'annulation par la source, et la prise en acte de l'équipe s'il en est une. */
    public record VueAnnulation(String source, String le, String motif, String par, String priseLe) {
    }

    @Journalise(ActeJournalise.CONSULTER_LES_CHANGEMENTS_DE_SITUATION)
    public List<VueChangement> changements(ContexteAutorisation contexte, boolean aDeciderSeulement) {
        contexte.exigerPermission(TRAITER, Role.ROLE_TS_PILOTAGE);
        return sources.changements().recents(contexte, aDeciderSeulement, LIMITE).stream()
                .flatMap(changement -> usagerVisible(contexte, changement).map(usager -> vue(changement, usager))
                        .stream())
                .toList();
    }

    @Journalise(ActeJournalise.SUSPENDRE_APRES_UN_CHANGEMENT_DE_SITUATION)
    public VueChangement suspendre(ContexteAutorisation contexte, UUID identifiant,
                                   SuspendreLesServices.CommandeSuspension commande) {
        ChangementDeSituation changement = aDecider(contexte, identifiant);
        return sources.transaction().executer(() -> {
            UUID faite = suspension.suspendre(contexte, changement.usager().valeur(), commande);
            return decider(contexte, changement, new ChangementDeSituation.Decision(ChangementDeSituation.Issue.SUSPENDU,
                    Optional.of(faite), commande.precision(),
                    contexte.identifiantUtilisateur(), horloge.instant()));
        });
    }

    @Journalise(ActeJournalise.ECARTER_UN_CHANGEMENT_DE_SITUATION)
    public VueChangement ecarter(ContexteAutorisation contexte, UUID identifiant, String motif) {
        ChangementDeSituation changement = aDecider(contexte, identifiant);
        return decider(contexte, changement, new ChangementDeSituation.Decision(ChangementDeSituation.Issue.ECARTE,
                Optional.empty(), motif, contexte.identifiantUtilisateur(), horloge.instant()));
    }

    /** L'équipe a vu l'annulation et dit ce qu'elle en conclut; rien n'est repris ni levé ici. */
    @Journalise(ActeJournalise.PRENDRE_ACTE_D_UNE_ANNULATION_DE_SITUATION)
    public VueChangement prendreActe(ContexteAutorisation contexte, UUID identifiant, String motif) {
        ChangementDeSituation pris = aDecider(contexte, identifiant).prendreActe(new ChangementDeSituation.PriseEnActe(
                motif, contexte.identifiantUtilisateur(), horloge.instant()));
        sources.changements().prendreActe(pris);
        return vue(contexte, pris);
    }

    private ChangementDeSituation aDecider(ContexteAutorisation contexte, UUID identifiant) {
        contexte.exigerPermission(TRAITER, Role.ROLE_TS_PILOTAGE);
        ChangementDeSituation changement = sources.changements().parIdentifiant(contexte, identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.interfacage.changement-situation-introuvable",
                        "Changement de situation introuvable."));
        sources.portee().exiger(contexte, TRAITER, changement.usager());
        return changement;
    }

    private VueChangement decider(ContexteAutorisation contexte, ChangementDeSituation changement,
                                  ChangementDeSituation.Decision decision) {
        ChangementDeSituation decide = changement.decider(decision);
        sources.changements().decider(decide);
        return vue(contexte, decide);
    }

    private VueChangement vue(ContexteAutorisation contexte, ChangementDeSituation changement) {
        Usager usager = sources.usagers().parIdentifiant(contexte, changement.usager())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.interfacage.usager-introuvable",
                        "Usager introuvable."));
        return vue(changement, usager);
    }

    /** L'usager du changement, s'il existe et que la portée d'équipe le laisse voir. */
    private Optional<Usager> usagerVisible(ContexteAutorisation contexte, ChangementDeSituation changement) {
        try {
            sources.portee().exiger(contexte, TRAITER, changement.usager());
        } catch (AccesRefuse horsDePortee) {
            return Optional.empty();
        }
        return sources.usagers().parIdentifiant(contexte, changement.usager());
    }

    private static VueChangement vue(ChangementDeSituation changement, Usager usager) {
        Optional<ChangementDeSituation.Decision> decision = changement.decision();
        return new VueChangement(changement.identifiant().toString(), changement.usager().valeur().toString(),
                usager.nomAffichage(), changement.nature().name(), changement.nature().enClair(),
                changement.nature().proposeUneSuspension(), changement.survenue().toString(),
                changement.signalement().source(), changement.signalement().le().toString(), changement.estADecider(),
                decision.map(retenue -> retenue.issue().name()).orElse(null),
                decision.flatMap(ChangementDeSituation.Decision::suspension).map(UUID::toString).orElse(null),
                decision.map(ChangementDeSituation.Decision::motif).filter(motif -> !motif.isEmpty()).orElse(null),
                decision.map(ChangementDeSituation.Decision::par).orElse(null),
                decision.map(ChangementDeSituation.Decision::le).map(Instant::toString).orElse(null),
                changement.annulation().map(GererLesChangementsDeSituation::vue).orElse(null));
    }

    private static VueAnnulation vue(ChangementDeSituation.Annulation annulation) {
        return new VueAnnulation(annulation.source(), annulation.le().toString(),
                annulation.acte().map(ChangementDeSituation.PriseEnActe::motif).orElse(null),
                annulation.acte().map(ChangementDeSituation.PriseEnActe::par).orElse(null),
                annulation.acte().map(acte -> acte.le().toString()).orElse(null));
    }
}
