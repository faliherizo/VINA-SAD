package ca.vinaitsolution.telesoin.application.demande;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueDemande;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueEvenement;
import ca.vinaitsolution.telesoin.domain.chronologie.ComplementDElement;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Prestation;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLHistorique;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.EvenementDeDemande;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Les demandes de services d'un usager dans la chronologie et l'historique du dossier (critères 2.3, 3.4
 * et 3.6 du Devis, ADR-0029, ADR-0042), sous les droits de leur propre lecture
 * ({@link ConsulterLesDemandes#consulter}) : la consultation des demandes, et la portée d'équipe demande
 * par demande — une demande d'une équipe qui n'est pas la sienne ne se montre pas.
 *
 * <p>La demande se range à sa réception; ses pas — réception, assignation, priorisation, transitions,
 * première intervention, orientation — se lisent sous elle, dans les termes de la version du cycle qu'elle
 * suit. À l'historique, chaque pas est une ligne.
 */
public class DemandesAuDossier implements SourceDeLaChronologie, SourceDeLHistorique {

    private static final RubriqueDuDossier RUBRIQUE = RubriqueDuDossier.DEMANDE_DE_SERVICES;
    private static final Map<EvenementDeDemande.Nature, String> NATURES = new EnumMap<>(Map.of(
            EvenementDeDemande.Nature.RECEPTION, "Réception",
            EvenementDeDemande.Nature.TRANSITION, "Changement d'état",
            EvenementDeDemande.Nature.ASSIGNATION, "Assignation",
            EvenementDeDemande.Nature.PRIORISATION, "Priorité",
            EvenementDeDemande.Nature.ECHEANCE, "Échéance",
            EvenementDeDemande.Nature.COMPLETUDE, "Éléments manquants",
            EvenementDeDemande.Nature.PREMIERE_INTERVENTION, "Première intervention",
            EvenementDeDemande.Nature.ORIENTATION, "Orientation"));

    private final AccesAuxDemandes acces;

    public DemandesAuDossier(SourcesDesDemandes sources) {
        this.acces = new AccesAuxDemandes(sources);
    }

    @Override
    public CleDeModule module() {
        return new CleDeModule("demandes");
    }

    @Override
    public Set<RubriqueDuDossier> rubriques() {
        return Set.of(RUBRIQUE);
    }

    @Override
    public boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.estLisible(() -> AccesAuxDemandes.exigerLaConsultation(contexte));
    }

    @Override
    public List<ElementDeChronologie> elements(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> AccesAuxDemandes.exigerLaConsultation(contexte),
                () -> demandes(contexte, usager).stream().map(DemandesAuDossier::element).toList());
    }

    @Override
    public List<ModificationDuDossier> modifications(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> AccesAuxDemandes.exigerLaConsultation(contexte), () -> {
            List<ModificationDuDossier> modifications = new ArrayList<>();
            for (Lue lue : demandes(contexte, usager)) {
                lue.pas().forEach(pas -> modifications.add(new ModificationDuDossier(
                        new ElementDeChronologie.Reference(pas.identifiant(), RUBRIQUE),
                        new ModificationDuDossier.Description("Demande « " + lue.vue().objet() + " »",
                                changements(pas.vue())),
                        pas.vue().auteur(), pas.vue().consigneA())));
            }
            return modifications;
        });
    }

    /** Les demandes de l'usager que la portée couvre, rédigées avec leurs pas. */
    private List<Lue> demandes(ContexteAutorisation contexte, IdentifiantUsager usager) {
        RedactionDesVues redaction = new RedactionDesVues(acces, contexte);
        return acces.sources().demandes().deLUsager(contexte, usager).stream()
                .filter(demande -> acces.couvre(contexte, AccesAuxDemandes.CONSULTER, demande.equipe()))
                .map(demande -> {
                    DefinitionDeCycleDeVie cycle = redaction.cycleDe(demande);
                    List<Pas> pas = acces.sources().demandes().historique(contexte, demande.identifiant()).stream()
                            .map(ligne -> new Pas(ligne.identifiant().toString(), redaction.evenement(ligne, cycle)))
                            .toList();
                    return new Lue(demande, redaction.demande(demande), pas);
                })
                .toList();
    }

    private static ElementDeChronologie element(Lue lue) {
        VueDemande vue = lue.vue();
        String auteur = lue.pas().stream().filter(pas -> pas.vue().nature().equals(
                        EvenementDeDemande.Nature.RECEPTION.name())).map(pas -> pas.vue().auteur()).findFirst()
                .orElse(null);
        ElementDeChronologie element = ElementDeChronologie.de(
                new ElementDeChronologie.Reference(vue.identifiant(), RUBRIQUE),
                new ElementDeChronologie.Contenu(vue.objet(), "Service : %s\nÉtat : %s\nPriorité : %s".formatted(
                        vue.service().libelle(), vue.libelleEtat(), vue.priorite().libelle())),
                new ElementDeChronologie.Imputation(auteur, Optional.of(lue.demande().equipe()), vue.recueA(),
                        vue.recueA()))
                .porte(Prestation.duService(new Prestation.Valeur(vue.service().id(), vue.service().libelle())));
        for (Pas pas : lue.pas()) {
            element = element.complete(new ComplementDElement(nature(pas.vue()),
                    String.join(" — ", changements(pas.vue())), pas.vue().auteur(), pas.vue().survenueA()));
        }
        return element;
    }

    private static String nature(VueEvenement pas) {
        return NATURES.get(EvenementDeDemande.Nature.valueOf(pas.nature()));
    }

    /** Ce que le pas a changé, en clair : l'état atteint, la valeur avant et après, le motif. */
    private static List<String> changements(VueEvenement pas) {
        List<String> changements = new ArrayList<>();
        String nature = nature(pas);
        if (pas.avant() != null || pas.apres() != null) {
            changements.add("%s : %s → %s".formatted(nature, enClair(pas.avant()), enClair(pas.apres())));
        } else if (pas.libelleTransition() != null) {
            changements.add("%s : %s (%s)".formatted(nature, pas.libelleEtat(), pas.libelleTransition()));
        } else {
            changements.add("%s : %s".formatted(nature, pas.libelleEtat()));
        }
        Optional.ofNullable(pas.motif()).ifPresent(motif -> changements.add("Motif : " + motif));
        return changements;
    }

    private static String enClair(String valeur) {
        return valeur == null ? "(aucun)" : valeur;
    }

    /** Une demande, sa vue, et ses pas rédigés. */
    private record Lue(DemandeDeService demande, VueDemande vue, List<Pas> pas) {
    }

    private record Pas(String identifiant, VueEvenement vue) {
    }
}
