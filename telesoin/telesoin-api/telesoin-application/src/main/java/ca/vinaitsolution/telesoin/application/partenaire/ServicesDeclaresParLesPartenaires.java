package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.partenaire.AccesAuxPartenaires.AuPortail;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotServicesDeclares;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Decision;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Declaration;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Prestation;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServicesRendusDesServicesDeclares;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Les services que les partenaires déclarent avoir rendus hors plan (critère 8.5, ADR-0081). Le partenaire confirme
 * déjà les visites planifiées par l'établissement (ADR-0047); ici, il déclare depuis son portail un service rendu sur
 * son mandat en cours que personne n'avait planifié. L'équipe qui suit le mandat le reconnaît ou le conteste, motivé,
 * une seule fois.
 */
public class ServicesDeclaresParLesPartenaires {

    /** L'auteur d'une reconnaissance d'office : la règle du type, jamais une personne (ADR-0141). */
    static final String DECIDE_PAR_LA_REGLE = "regle-du-type-de-partenaire";
    static final String RECONNU_D_OFFICE = "Reconnu d'office : le type du partenaire ne demande pas d'approbation.";

    private final AccesAuxPartenaires acces;
    private final DepotServicesDeclares services;
    private final Rattachements rattachements;

    /**
     * Le rattachement d'un service reconnu au service rendu de son occurrence (ADR-0135) : le suivi des services rendus
     * qui le fait, l'établissement qui le règle (éteint par défaut), et la transaction qui écrit la décision et le
     * rattachement ensemble.
     */
    public record Rattachements(ServicesRendusDesServicesDeclares servicesRendus,
                                Predicate<IdentifiantEtablissement> regle, Consumer<Runnable> transaction) {

        /** Aucun rattachement : un service reconnu reste une déclaration. */
        public static Rattachements aucun() {
            return new Rattachements(ServicesRendusDesServicesDeclares.aucun(), etablissement -> false, Runnable::run);
        }
    }

    public ServicesDeclaresParLesPartenaires(SourcesDesPartenaires sources, DepotServicesDeclares services) {
        this(sources, services, Rattachements.aucun());
    }

    public ServicesDeclaresParLesPartenaires(SourcesDesPartenaires sources, DepotServicesDeclares services,
                                             Rattachements rattachements) {
        this.acces = new AccesAuxPartenaires(sources);
        this.services = services;
        this.rattachements = rattachements;
    }

    /** Le jour, la durée en minutes et ce qui a été fait. */
    public record CommandeService(LocalDate rendu, Integer dureeEnMinutes, String description) {
    }

    /** Reconnu, ou contesté avec un motif. */
    public record CommandeDecision(Boolean reconnu, String motif) {
    }

    public record VueServiceDeclare(String identifiant, String mandat, String rendu, int dureeEnMinutes,
                                    String description, String declarePar, String declareLe, String etat,
                                    String motif, String decidePar, String decideLe) {
    }

    @Journalise(ActeJournalise.DECLARER_UN_SERVICE_PAR_LE_PARTENAIRE)
    public List<VueServiceDeclare> declarer(ContexteAutorisation contexte, String mandat, CommandeService commande) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        AuPortail auPortail = acces.exigerLaFonction(contexte, FonctionDuPortail.SERVICES_DECLARES);
        Mandat lu = acces.mandatDuPartenaire(contexte, mandat, auPortail.partenaire());
        auPortail.regles().exigerLeMandatDansLaDuree(lu.confieLe(), acces.maintenant(contexte));
        if (commande == null || commande.dureeEnMinutes() == null) {
            throw new RegleMetierViolee("refus.application.partenaire.indiquez-jour-duree-ete-fait",
                    "Indiquez le jour, la durée et ce qui a été fait.");
        }
        ZoneId zone = acces.horloge(contexte).getZone();
        ServiceDeclareParLePartenaire declare = ServiceDeclareParLePartenaire.declarer(acces.nouvelIdentifiant(), lu,
                new Prestation(commande.rendu(), commande.dureeEnMinutes(), commande.description()),
                new Declaration(contexte.identifiantUtilisateur(), acces.maintenant(contexte),
                        acces.aujourdhui(contexte), LocalDate.ofInstant(lu.confieLe(), zone)));
        services.declarer(declare);
        if (!auPortail.regles().approbationDesServicesDeclares()) {
            reconnaitreDOffice(contexte, declare);
        }
        return mesServices(contexte);
    }

    /** Au portail : les services déclarés sur les mandats du partenaire de la personne, et leur décision. */
    @Journalise(ActeJournalise.CONSULTER_LE_PORTAIL_PARTENAIRE)
    public List<VueServiceDeclare> mesServices(ContexteAutorisation contexte) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        Partenaire partenaire = acces.exigerLaFonction(contexte, FonctionDuPortail.SERVICES_DECLARES).partenaire();
        List<UUID> mandats = acces.sources().mandats().duPartenaire(contexte, partenaire.identifiant()).stream()
                .map(Mandat::identifiant).toList();
        return services.desMandats(contexte, mandats).stream().map(service -> vue(contexte, service)).toList();
    }

    @Journalise(ActeJournalise.CONSULTER_LES_SERVICES_DECLARES)
    public List<VueServiceDeclare> duMandat(ContexteAutorisation contexte, String mandat) {
        AccesAuxPartenaires.exigerLaGestionDesMandats(contexte);
        Mandat lu = acces.mandatDesEquipes(contexte, mandat, AccesAuxPartenaires.GERER_LES_MANDATS);
        return services.desMandats(contexte, List.of(lu.identifiant())).stream()
                .map(service -> vue(contexte, service)).toList();
    }

    @Journalise(ActeJournalise.DECIDER_D_UN_SERVICE_DECLARE)
    public List<VueServiceDeclare> decider(ContexteAutorisation contexte, String mandat, String service,
                                           CommandeDecision commande) {
        AccesAuxPartenaires.exigerLaGestionDesMandats(contexte);
        Mandat lu = acces.mandatDesEquipes(contexte, mandat, AccesAuxPartenaires.GERER_LES_MANDATS);
        ServiceDeclareParLePartenaire trouve = services.service(contexte, AccesAuxPartenaires.cle(service, "Service"))
                .filter(candidat -> candidat.mandat().equals(lu.identifiant()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.service-declare-introuvable",
                        "Service déclaré introuvable : {{service}}",
                        ParametreDeRefus.texte("service", String.valueOf(service))));
        if (commande == null || commande.reconnu() == null) {
            throw new RegleMetierViolee("refus.application.partenaire.dites-si-service-reconnu-conteste",
                    "Dites si le service est reconnu ou contesté.");
        }
        ServiceDeclareParLePartenaire decide = trouve.decider(new Decision(commande.reconnu(), commande.motif(),
                contexte.identifiantUtilisateur(), acces.maintenant(contexte)));
        rattachements.transaction().accept(() -> {
            services.decider(decide);
            rattacherSiReconnu(contexte, lu, decide);
        });
        return duMandat(contexte, mandat);
    }

    /**
     * Le type du partenaire ne demande pas d'approbation (critère 8.3, ADR-0141) : le service déclaré est reconnu à la
     * déclaration, par la règle et non par une personne — la décision le dit. Il n'est pas rattaché à un service rendu :
     * ce rattachement crée une saisie administrative, qu'une personne signe (ADR-0135).
     */
    private void reconnaitreDOffice(ContexteAutorisation contexte, ServiceDeclareParLePartenaire declare) {
        services.decider(declare.decider(new Decision(true, RECONNU_D_OFFICE, DECIDE_PAR_LA_REGLE,
                acces.maintenant(contexte))));
    }

    /**
     * Un service reconnu devient le service rendu de l'occurrence qu'il concerne, si l'établissement le règle (critère
     * 8.5, ADR-0135). La décision ne se prend qu'une fois : le rattachement non plus.
     */
    private void rattacherSiReconnu(ContexteAutorisation contexte, Mandat mandat, ServiceDeclareParLePartenaire decide) {
        if (!decide.decision().map(Decision::reconnu).orElse(false)
                || !rattachements.regle().test(contexte.etablissement())) {
            return;
        }
        rattachements.servicesRendus().rattacher(contexte, mandat, decide)
                .ifPresent(rattachement -> services.rattacher(decide, rattachement));
    }

    private VueServiceDeclare vue(ContexteAutorisation contexte, ServiceDeclareParLePartenaire service) {
        Function<Instant, String> local = instant -> instant.atZone(acces.horloge(contexte).getZone())
                .toLocalDateTime().toString();
        Prestation prestation = service.prestation();
        String etat = service.decision().map(decision -> decision.reconnu() ? "RECONNU" : "CONTESTE")
                .orElse("A_DECIDER");
        return new VueServiceDeclare(service.identifiant().toString(), service.mandat().toString(),
                prestation.rendu().toString(), prestation.dureeEnMinutes(), prestation.description(),
                service.declarePar(), local.apply(service.declareLe()), etat,
                service.decision().map(Decision::motif).orElse(null),
                service.decision().map(Decision::par).orElse(null),
                service.decision().map(decision -> local.apply(decision.le())).orElse(null));
    }
}
