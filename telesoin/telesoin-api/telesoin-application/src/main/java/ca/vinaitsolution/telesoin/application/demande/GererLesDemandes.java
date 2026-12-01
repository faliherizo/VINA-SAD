package ca.vinaitsolution.telesoin.application.demande;

import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueDemande;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.demande.CycleDeVieDesDemandes;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotRattachementsDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.RattachementDeLUsager;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Réception et traitement des demandes de services (critères 2.2 et 2.3 du Devis, ADR-0029) :
 * recevoir, faire avancer selon le cycle de vie configuré, assigner et réassigner, prioriser, reporter
 * l'échéance, noter ce qui manque, déclarer la première intervention.
 *
 * <p>Chaque geste exige sa permission, se fait dans la portée d'équipe de la personne, laisse une ligne
 * imputée à l'historique de la demande et un acte au journal d'utilisation : l'historique dit ce qui a
 * changé et pourquoi, le journal qui a agi.
 */
public class GererLesDemandes {

    private final AccesAuxDemandes acces;
    private final DepotRattachementsDesUsagers rattachements;

    public GererLesDemandes(SourcesDesDemandes sources, DepotRattachementsDesUsagers rattachements) {
        this.acces = new AccesAuxDemandes(sources);
        this.rattachements = rattachements;
    }

    /**
     * Ce qui est reçu : pour qui, quel service, d'où, à quelle priorité, et l'équipe qui la prend.
     * Le programme et le territoire sont facultatifs; à défaut de territoire, celui de l'usager est
     * repris de son rattachement. La date de réception, à défaut, est maintenant.
     */
    public record CommandeReception(UUID usager, UUID service, UUID programme, String territoire, UUID provenance,
                                    UUID priorite, Instant echeance, String objet, String elementsManquants,
                                    UUID equipe, Instant recueA) {
    }

    @Journalise(ActeJournalise.RECEVOIR_UNE_DEMANDE)
    public VueDemande recevoir(ContexteAutorisation contexte, CommandeReception commande) {
        AccesAuxDemandes.exigerLaReception(contexte);
        IdentifiantUsager usager = usagerExistant(contexte, commande.usager());
        Equipe equipe = acces.equipeActive(contexte, commande.equipe());
        acces.exigerLaPortee(contexte, AccesAuxDemandes.RECEVOIR, equipe.identifiant());
        DemandeDeService.Rattachements lies = rattacher(contexte, usager, commande);
        IdentifiantValeur priorite = active(contexte, ReferentielsDesDemandes.PRIORITE, commande.priorite());
        DemandeDeService.Acte acte = acces.acte(contexte);
        DemandeDeService demande = DemandeDeService.recevoir(new DemandeDeService.Reception(
                acces.sources().identifiants().get(), usager, contexte.etablissement(), lies,
                new DemandeDeService.Priorisation(priorite, commande.echeance()), commande.objet(),
                commande.elementsManquants(), equipe.identifiant(),
                commande.recueA() == null ? acte.maintenant() : commande.recueA()),
                acces.sources().cycles().enVigueur(contexte.etablissement(), CycleDeVieDesDemandes.OBJET), acte);
        acces.sources().demandes().enregistrer(demande);
        return new RedactionDesVues(acces, contexte).demande(demande);
    }

    /**
     * Fait avancer la demande selon la version du cycle qu'elle a retenue (critère 2.2). La permission
     * vient de la transition configurée, non d'un rôle codé.
     */
    @Journalise(ActeJournalise.FAIRE_AVANCER_UNE_DEMANDE)
    public VueDemande transiter(ContexteAutorisation contexte, String identifiant, String transition, String motif) {
        return modifier(contexte, identifiant, (demande, acte) -> {
            DefinitionDeCycleDeVie cycle = acces.cycleDe(demande);
            TransitionDuCycle permise = cycle.transition(transition, demande.position().etat());
            if (!contexte.possedePermission(permise.permission())) {
                throw new AccesRefuse("refus.application.demande.permission-requise-absente",
                        "Permission requise absente : {{permise}}",
                        ParametreDeRefus.texte("permise", String.valueOf(permise.permission())));
            }
            demande.transiter(cycle, transition, motif, acte);
        });
    }

    /**
     * Confie la demande à un membre de son équipe, ou la rend à l'équipe (intervenant vide). On ne
     * confie pas une demande à quelqu'un qui n'est pas de l'équipe qui la porte.
     */
    @Journalise(ActeJournalise.ASSIGNER_UNE_DEMANDE)
    public VueDemande assigner(ContexteAutorisation contexte, String identifiant, String intervenant, String motif) {
        return modifier(contexte, identifiant, (demande, acte) -> {
            if (intervenant != null && !intervenant.isBlank()) {
                Equipe equipe = acces.equipeActive(contexte, demande.equipe().valeur());
                if (!equipe.compte(intervenant.strip())) {
                    throw new RegleMetierViolee("refus.application.demande.membre-equipe",
                            "« {{intervenant}} » n'est pas membre de l'équipe « {{equipe}} ».",
                            ParametreDeRefus.texte("intervenant", String.valueOf(intervenant.strip())),
                            ParametreDeRefus.texte("equipe", String.valueOf(equipe.libelle())));
                }
            }
            demande.assigner(intervenant, motif, acte);
        });
    }

    @Journalise(ActeJournalise.PRIORISER_UNE_DEMANDE)
    public VueDemande prioriser(ContexteAutorisation contexte, String identifiant, UUID priorite, String motif) {
        return modifier(contexte, identifiant, (demande, acte) -> demande.prioriser(
                active(contexte, ReferentielsDesDemandes.PRIORITE, priorite), motif, acte));
    }

    @Journalise(ActeJournalise.PRIORISER_UNE_DEMANDE)
    public VueDemande reporter(ContexteAutorisation contexte, String identifiant, Instant echeance, String motif) {
        return modifier(contexte, identifiant, (demande, acte) -> demande.reporter(echeance, motif, acte));
    }

    @Journalise(ActeJournalise.COMPLETER_UNE_DEMANDE)
    public VueDemande completer(ContexteAutorisation contexte, String identifiant, String elementsManquants) {
        return modifier(contexte, identifiant, (demande, acte) -> demande.completer(elementsManquants, acte));
    }

    /**
     * Déclare la date de la première intervention (critère 2.3). Saisie à la main tant qu'aucune
     * intervention planifiée ne se rattache à une demande (ADR-0029).
     */
    @Journalise(ActeJournalise.DECLARER_LA_PREMIERE_INTERVENTION)
    public VueDemande declarerPremiereIntervention(ContexteAutorisation contexte, String identifiant, Instant le) {
        return modifier(contexte, identifiant, (demande, acte) -> demande.declarerPremiereIntervention(le, acte));
    }

    private VueDemande modifier(ContexteAutorisation contexte, String identifiant,
                                BiConsumer<DemandeDeService, DemandeDeService.Acte> geste) {
        AccesAuxDemandes.exigerLeTraitement(contexte);
        DemandeDeService demande = acces.demande(contexte, identifiant, AccesAuxDemandes.TRAITER);
        geste.accept(demande, acces.acte(contexte));
        acces.sources().demandes().enregistrer(demande);
        return new RedactionDesVues(acces, contexte).demande(demande);
    }

    private IdentifiantUsager usagerExistant(ContexteAutorisation contexte, UUID usager) {
        if (usager == null) {
            throw new RegleMetierViolee("refus.application.demande.demande-faite-usager-registre-choisissez",
                    "Une demande est faite pour un usager du registre : choisissez-le.");
        }
        IdentifiantUsager identifiant = new IdentifiantUsager(usager);
        acces.sources().usagers().parIdentifiant(contexte, identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.demande.usager-introuvable",
                        "Usager introuvable : {{usager}}",
                        ParametreDeRefus.texte("usager", String.valueOf(usager))));
        return identifiant;
    }

    private DemandeDeService.Rattachements rattacher(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                     CommandeReception commande) {
        IdentifiantValeur service = active(contexte, ReferentielsDeLOrganisation.SERVICE_OFFERT, commande.service());
        IdentifiantValeur provenance = active(contexte, ReferentielsDesDemandes.PROVENANCE, commande.provenance());
        Optional<IdentifiantValeur> programme = Optional.ofNullable(commande.programme())
                .map(id -> active(contexte, ReferentielsDeLOrganisation.PROGRAMME, id));
        return new DemandeDeService.Rattachements(service, programme, territoire(contexte, usager, commande.territoire()),
                provenance);
    }

    private Optional<String> territoire(ContexteAutorisation contexte, IdentifiantUsager usager, String saisi) {
        if (saisi == null || saisi.isBlank()) {
            return rattachements.deCes(contexte, List.of(usager)).stream().findFirst()
                    .flatMap(RattachementDeLUsager::territoire);
        }
        Territoire territoire = acces.sources().organisation().territoire(contexte, saisi.strip())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.demande.territoire-introuvable",
                        "Territoire introuvable : {{saisi}}",
                        ParametreDeRefus.texte("saisi", String.valueOf(saisi.strip()))));
        if (!territoire.actif()) {
            throw new RegleMetierViolee("refus.application.demande.territoire-desactive",
                    "Le territoire « {{territoire}} » est désactivé.",
                    ParametreDeRefus.texte("territoire", String.valueOf(territoire.libelle())));
        }
        return Optional.of(territoire.code());
    }

    private IdentifiantValeur active(ContexteAutorisation contexte, String type, UUID valeur) {
        return acces.sources().referentiels().exigerActive(contexte.etablissement(), type, valeur).id();
    }
}
