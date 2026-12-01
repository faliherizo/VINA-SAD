package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotFaitsICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSCPropose;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitRecuDICLSC;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Les faits reçus d'I-CLSC, à décider par l'équipe (critères 19.8 et 3.1, ADR-0112), à portée d'équipe et sous la
 * permission des changements de situation : accepter un fait le dit pris en compte — un identifiant I-CLSC reçu est
 * alors porté à la fiche —, l'écarter exige un motif.
 */
public class TraiterLesFaitsDICLSC {

    static final String TRAITER = GererLesChangementsDeSituation.TRAITER;
    static final int LIMITE = 200;

    private final Sources sources;
    private final RecevoirDICLSC reception;
    private final Clock horloge;

    /** Les faits, les usagers et leurs fiches, la portée d'équipe, et la transaction qui lie décision et fiche. */
    public record Sources(DepotFaitsICLSC faits, DepotUsagers usagers, DepotFichesUsager fiches,
                          PorteeDAccesAuDossier portee, TransactionUnique transaction) {
    }

    /** Un fait reçu tel que l'équipe le voit, décision comprise. */
    public record VueFait(String identifiant, String usager, String nomUsager, String nature, String libelleNature,
                          String identifiantICLSC, String objet, String survenu, String codeDeService, String detail,
                          String recuLe, boolean aDecider, String issue, String motif, String decidePar,
                          String decideLe) {
    }

    public TraiterLesFaitsDICLSC(Sources sources, RecevoirDICLSC reception, Clock horloge) {
        this.sources = sources;
        this.reception = reception;
        this.horloge = horloge;
    }

    @Journalise(ActeJournalise.CONSULTER_LES_FAITS_RECUS_D_ICLSC)
    public List<VueFait> faits(ContexteAutorisation contexte, boolean aDeciderSeulement) {
        contexte.exigerPermission(TRAITER, Role.ROLE_TS_PILOTAGE);
        return sources.faits().recents(contexte, aDeciderSeulement, LIMITE).stream()
                .flatMap(fait -> visible(contexte, fait).map(usager -> vue(fait, usager)).stream()).toList();
    }

    @Journalise(ActeJournalise.DECIDER_UN_FAIT_RECU_D_ICLSC)
    public VueFait accepter(ContexteAutorisation contexte, UUID identifiant, String motif) {
        FaitICLSCPropose fait = aDecider(contexte, identifiant);
        return sources.transaction().executer(() -> {
            if (fait.fait().nature() == FaitRecuDICLSC.Nature.IDENTIFIANT) {
                porter(contexte, fait);
            }
            return decider(contexte, fait, FaitICLSCPropose.Issue.ACCEPTE, motif);
        });
    }

    @Journalise(ActeJournalise.DECIDER_UN_FAIT_RECU_D_ICLSC)
    public VueFait ecarter(ContexteAutorisation contexte, UUID identifiant, String motif) {
        return decider(contexte, aDecider(contexte, identifiant), FaitICLSCPropose.Issue.ECARTE, motif);
    }

    /** L'identifiant I-CLSC porté à la fiche; s'il l'est déjà par une autre fiche, c'est un doublon à examiner. */
    private void porter(ContexteAutorisation contexte, FaitICLSCPropose fait) {
        ValeurDeReferentiel iclsc = reception.systemeICLSC(contexte).orElseThrow(() -> new RegleMetierViolee("refus.application.interfacage.systeme-source-iclsc-declare-referentiel-systemes-sources",
                "Le système source « ICLSC » n'est pas déclaré au référentiel des systèmes sources."));
        Optional<IdentifiantUsager> porteur = sources.fiches().porteurDeLIdentifiant(contexte,
                new IdentifiantSource(iclsc.id(), fait.fait().identifiantICLSC()));
        if (porteur.isPresent() && !porteur.get().equals(fait.usager())) {
            throw new RegleMetierViolee("refus.application.interfacage.autre-fiche-porte-deja-identifiant-i-clsc",
                    "Une autre fiche porte déjà cet identifiant I-CLSC : examinez le doublon.");
        }
        new IdentifiantDeLIndex(iclsc, fait.fait().identifiantICLSC(), contexte.identifiantUtilisateur(),
                horloge.instant()).porter(sources.fiches(), contexte, fait.usager());
    }

    private FaitICLSCPropose aDecider(ContexteAutorisation contexte, UUID identifiant) {
        contexte.exigerPermission(TRAITER, Role.ROLE_TS_PILOTAGE);
        FaitICLSCPropose fait = sources.faits().parIdentifiant(contexte, identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.interfacage.fait-recu-i-clsc-introuvable",
                        "Fait reçu d'I-CLSC introuvable."));
        sources.portee().exiger(contexte, TRAITER, fait.usager());
        return fait;
    }

    private VueFait decider(ContexteAutorisation contexte, FaitICLSCPropose fait, FaitICLSCPropose.Issue issue,
                            String motif) {
        FaitICLSCPropose decide = fait.decider(new FaitICLSCPropose.Decision(issue, motif,
                contexte.identifiantUtilisateur(), horloge.instant()));
        sources.faits().decider(decide);
        return vue(decide, sources.usagers().parIdentifiant(contexte, decide.usager())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.interfacage.usager-introuvable",
                        "Usager introuvable.")));
    }

    private Optional<Usager> visible(ContexteAutorisation contexte, FaitICLSCPropose fait) {
        try {
            sources.portee().exiger(contexte, TRAITER, fait.usager());
        } catch (AccesRefuse horsDePortee) {
            return Optional.empty();
        }
        return sources.usagers().parIdentifiant(contexte, fait.usager());
    }

    private static VueFait vue(FaitICLSCPropose propose, Usager usager) {
        FaitRecuDICLSC fait = propose.fait();
        Optional<FaitICLSCPropose.Decision> decision = propose.decision();
        return new VueFait(propose.identifiant().toString(), usager.identifiant().valeur().toString(),
                usager.nomAffichage(), fait.nature().name(), fait.nature().enClair(), fait.identifiantICLSC(),
                fait.objet(), fait.survenu().toString(), fait.codeDeService(),
                fait.nature() == FaitRecuDICLSC.Nature.IDENTIFIANT ? "" : fait.detail(), propose.recuLe().toString(),
                propose.estADecider(), decision.map(retenue -> retenue.issue().name()).orElse(null),
                decision.map(FaitICLSCPropose.Decision::motif).filter(motif -> !motif.isEmpty()).orElse(null),
                decision.map(FaitICLSCPropose.Decision::par).orElse(null),
                decision.map(FaitICLSCPropose.Decision::le).map(Instant::toString).orElse(null));
    }
}
