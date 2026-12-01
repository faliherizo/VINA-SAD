package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueChoix;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueMandat;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partenaire.CoteDeLEchange;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.MessageDeMandat;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Signalement;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Le suivi, par l'établissement, des mandats confiés aux partenaires (critères 8.4 et 8.5 du Devis,
 * ADR-0047) : les mandats que suivent ses équipes, les messages échangés, les signalements du partenaire à
 * prendre en charge, et la fin d'un mandat.
 *
 * <p>Portée d'équipe : l'équipe qui a orienté la demande suit le mandat. Les messages et signalements ne se
 * lisent que si l'usager admet encore le partage avec les partenaires, et ne s'écrivent qu'à cette condition.
 */
public class SuivreLesMandatsDesPartenaires {

    private final AccesAuxPartenaires acces;

    public SuivreLesMandatsDesPartenaires(SourcesDesPartenaires sources) {
        this.acces = new AccesAuxPartenaires(sources);
    }

    @Journalise(ActeJournalise.CONSULTER_LES_MANDATS_DES_PARTENAIRES)
    public List<VueMandat> mandats(ContexteAutorisation contexte) {
        AccesAuxPartenaires.exigerLaConsultationDesMandats(contexte);
        return vues(contexte, acces.sources().mandats().desEquipes(contexte,
                acces.porteeDe(contexte, AccesAuxPartenaires.CONSULTER_LES_MANDATS)));
    }

    @Journalise(ActeJournalise.ECRIRE_A_UN_PARTENAIRE)
    public VueMandat ecrire(ContexteAutorisation contexte, String mandat, String texte) {
        AccesAuxPartenaires.exigerLaGestionDesMandats(contexte);
        Mandat lu = acces.mandatDesEquipes(contexte, mandat, AccesAuxPartenaires.GERER_LES_MANDATS);
        lu.exigerEnCours();
        acces.exigerLePartage(contexte, lu.usager());
        acces.sources().mandats().ecrire(new MessageDeMandat(acces.nouvelIdentifiant(), lu.identifiant(),
                contexte.identifiantUtilisateur(), CoteDeLEchange.ETABLISSEMENT, acces.maintenant(contexte), texte));
        return vues(contexte, List.of(lu)).getFirst();
    }

    @Journalise(ActeJournalise.PRENDRE_EN_CHARGE_UN_SIGNALEMENT)
    public VueMandat prendreEnCharge(ContexteAutorisation contexte, String signalement, String suite) {
        AccesAuxPartenaires.exigerLaGestionDesMandats(contexte);
        Signalement lu = acces.sources().mandats().signalement(contexte,
                        AccesAuxPartenaires.cle(signalement, "Signalement"))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.signalement-introuvable",
                        "Signalement introuvable : {{signalement}}",
                        ParametreDeRefus.texte("signalement", String.valueOf(signalement))));
        Mandat mandat = acces.mandatDesEquipes(contexte, lu.mandat().toString(), AccesAuxPartenaires.GERER_LES_MANDATS);
        Signalement pris = lu.prendreEnCharge(new Signalement.PriseEnCharge(contexte.identifiantUtilisateur(),
                acces.maintenant(contexte), suite));
        if (!acces.sources().mandats().prendreEnCharge(pris)) {
            throw new RegleMetierViolee("refus.application.partenaire.signalement-vient-etre-pris-charge-autre",
                    "Ce signalement vient d'être pris en charge par une autre personne : "
                    + "rechargez.");
        }
        return vues(contexte, List.of(mandat)).getFirst();
    }

    /** Met fin au mandat : le partenaire n'y voit plus rien de neuf et n'y confirme plus de service. */
    @Journalise(ActeJournalise.TERMINER_UN_MANDAT)
    public VueMandat terminer(ContexteAutorisation contexte, String mandat, String motif) {
        AccesAuxPartenaires.exigerLaGestionDesMandats(contexte);
        Mandat lu = acces.mandatDesEquipes(contexte, mandat, AccesAuxPartenaires.GERER_LES_MANDATS);
        Mandat termine = lu.terminer(new Mandat.Fin(contexte.identifiantUtilisateur(), acces.maintenant(contexte),
                motif));
        if (!acces.sources().mandats().terminer(termine)) {
            throw new RegleMetierViolee("refus.application.partenaire.mandat-vient-prendre-fin-autre-personne",
                    "Ce mandat vient de prendre fin par une autre personne : rechargez.");
        }
        return vues(contexte, List.of(termine)).getFirst();
    }

    private List<VueMandat> vues(ContexteAutorisation contexte, List<Mandat> mandats) {
        Map<UUID, VueChoix> noms = acces.sources().partenaires().partenaires(contexte).stream()
                .collect(Collectors.toMap(Partenaire::identifiant,
                        p -> new VueChoix(p.identifiant().toString(), p.fiche().nom())));
        Function<UUID, VueChoix> partenaire = id -> noms.getOrDefault(id, new VueChoix(id.toString(), "Partenaire"));
        return new RedactionDesPartenaires(acces, contexte).mandats(mandats, partenaire);
    }
}
