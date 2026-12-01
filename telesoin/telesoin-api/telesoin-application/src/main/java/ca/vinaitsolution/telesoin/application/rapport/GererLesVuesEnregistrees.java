package ca.vinaitsolution.telesoin.application.rapport;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.rapport.AffichageDuRapport;
import ca.vinaitsolution.telesoin.domain.rapport.DepotVuesEnregistrees;
import ca.vinaitsolution.telesoin.domain.rapport.FiltreDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import ca.vinaitsolution.telesoin.domain.rapport.VueEnregistree;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Vues de rapport enregistrées et partagées (critère 11.2 du Devis, ADR-0034).
 *
 * <p>Chacun enregistre les vues qu'il veut retrouver. Les partager à une équipe ou à l'établissement est
 * un droit à part ({@code rapports.vues.partager}), et une vue ne se partage qu'à une équipe dont son auteur
 * est membre : on ne publie pas dans l'espace d'une équipe à laquelle on n'appartient pas.
 *
 * <p>Une vue ne garde que des paramètres : l'ouvrir, c'est produire le rapport sous ses propres droits.
 * Celui qui ne peut pas produire un rapport ne le produira pas davantage par une vue qu'on lui partage.
 */
public class GererLesVuesEnregistrees {

    private final DepotVuesEnregistrees vues;
    private final DepotOrganisation organisation;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public GererLesVuesEnregistrees(DepotVuesEnregistrees vues, DepotOrganisation organisation, Clock horloge,
                                    Supplier<UUID> identifiants) {
        this.vues = vues;
        this.organisation = organisation;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /** Ce qu'un écran montre d'une vue : ses paramètres, son partage, et si elle est à la personne. */
    public record VueDeVue(String identifiant, String nom, String codeRapport, String titreRapport, int periodeJours,
                           String codeTerritoire, List<FiltreDeColonne> filtres, String triColonne, String triSens,
                           String partage, String equipe, String libelleEquipe, boolean mienne, Instant modifieeA) {
    }

    /** Les vues que la personne voit : les siennes, puis celles qu'on lui partage, par nom. */
    public List<VueDeVue> lister(ContexteAutorisation contexte) {
        contexte.exigerPermission("rapports.rapports.consulter", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_EXTRACTION);
        Map<IdentifiantEquipe, String> equipes = equipesActives(contexte);
        return vues.visibles(contexte.etablissement(), contexte.identifiantUtilisateur(), equipes.keySet()).stream()
                .filter(vue -> vue.estVisiblePar(contexte.identifiantUtilisateur(), equipes.keySet()))
                .map(vue -> vue(contexte, vue, equipes))
                .toList();
    }

    @Journalise(ActeJournalise.ENREGISTRER_UNE_VUE_DE_RAPPORT)
    public VueDeVue enregistrer(ContexteAutorisation contexte, VueEnregistree.Parametres parametres,
                                VueEnregistree.Partage partage) {
        Map<IdentifiantEquipe, String> equipes = exigerLeDroitDEnregistrer(contexte, partage);
        exigerUnNomLibre(contexte, parametres.nom(), null);
        VueEnregistree vue = VueEnregistree.nouvelle(identifiants.get(), contexte.etablissement(),
                contexte.identifiantUtilisateur(), parametres, partage, horloge.instant());
        vues.enregistrer(vue);
        return vue(contexte, vue, equipes);
    }

    @Journalise(ActeJournalise.ENREGISTRER_UNE_VUE_DE_RAPPORT)
    public VueDeVue modifier(ContexteAutorisation contexte, String identifiant, VueEnregistree.Parametres parametres,
                             VueEnregistree.Partage partage) {
        Map<IdentifiantEquipe, String> equipes = exigerLeDroitDEnregistrer(contexte, partage);
        VueEnregistree courante = sienne(contexte, identifiant, equipes.keySet());
        exigerUnNomLibre(contexte, parametres.nom(), courante.identifiant());
        VueEnregistree modifiee = courante.modifier(contexte.identifiantUtilisateur(), parametres, partage,
                horloge.instant());
        vues.enregistrer(modifiee);
        return vue(contexte, modifiee, equipes);
    }

    @Journalise(ActeJournalise.ENREGISTRER_UNE_VUE_DE_RAPPORT)
    public void supprimer(ContexteAutorisation contexte, String identifiant) {
        contexte.exigerPermission("rapports.rapports.produire", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_EXTRACTION);
        VueEnregistree vue = sienne(contexte, identifiant, equipesActives(contexte).keySet());
        vues.supprimer(contexte.etablissement(), vue.identifiant());
    }

    private Map<IdentifiantEquipe, String> exigerLeDroitDEnregistrer(ContexteAutorisation contexte,
                                                                    VueEnregistree.Partage partage) {
        contexte.exigerPermission("rapports.rapports.produire", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_EXTRACTION);
        Map<IdentifiantEquipe, String> equipes = equipesActives(contexte);
        if (partage.estPartage()) {
            contexte.exigerPermission("rapports.vues.partager", Role.ROLE_TS_PILOTAGE);
        }
        if (partage.portee() == PorteeDuPartage.EQUIPE && !equipes.containsKey(partage.equipe())) {
            throw new AccesRefuse("refus.application.rapport.vue-partage-vos-equipes-actives-seulement",
                    "Une vue se partage à l'une de vos équipes actives seulement.");
        }
        return equipes;
    }

    /**
     * La vue, si la personne la voit et en est l'auteur. Une vue qu'elle ne voit pas est « introuvable »,
     * pour ne pas en confirmer l'existence; une vue qu'on lui partage se lit, elle ne se modifie pas.
     */
    private VueEnregistree sienne(ContexteAutorisation contexte, String identifiant, Set<IdentifiantEquipe> equipes) {
        VueEnregistree vue = vues.vue(contexte.etablissement(), cle(identifiant))
                .filter(trouvee -> trouvee.estVisiblePar(contexte.identifiantUtilisateur(), equipes))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.rapport.vue-introuvable",
                        "Vue introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        if (!vue.appartientA(contexte.identifiantUtilisateur())) {
            throw new AccesRefuse("refus.application.rapport.seule-personne-qui-enregistre-vue-modifie-supprime",
                    "Seule la personne qui a enregistré cette vue la modifie ou la supprime.");
        }
        return vue;
    }

    private void exigerUnNomLibre(ContexteAutorisation contexte, String nom, UUID sauf) {
        if (vues.nomPris(contexte.etablissement(), contexte.identifiantUtilisateur(), nom, sauf)) {
            throw new RegleMetierViolee("refus.application.rapport.vous-avez-deja-vue-nommee",
                    "Vous avez déjà une vue nommée « {{nom}} ».",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
    }

    private Map<IdentifiantEquipe, String> equipesActives(ContexteAutorisation contexte) {
        return organisation.equipesDe(contexte, contexte.identifiantUtilisateur()).stream()
                .filter(Equipe::estActive)
                .collect(Collectors.toMap(Equipe::identifiant, Equipe::libelle, (premiere, seconde) -> premiere));
    }

    private VueDeVue vue(ContexteAutorisation contexte, VueEnregistree vue, Map<IdentifiantEquipe, String> equipes) {
        VueEnregistree.Parametres parametres = vue.parametres();
        AffichageDuRapport affichage = parametres.affichage();
        String equipe = vue.partage().equipeEventuelle().map(IdentifiantEquipe::toString).orElse(null);
        // L'auteur a pu quitter l'équipe à laquelle il avait partagé la vue : on la nomme quand même.
        Function<IdentifiantEquipe, String> libelle = cle -> equipes.containsKey(cle) ? equipes.get(cle)
                : organisation.equipe(contexte, cle).map(Equipe::libelle).orElse("Équipe retirée");
        return new VueDeVue(vue.identifiant().toString(), parametres.nom(), parametres.type().code(),
                parametres.type().titre(), parametres.periodeJours(), parametres.codeTerritoire(), affichage.filtres(),
                affichage.tri().map(tri -> tri.colonne()).orElse(null),
                affichage.tri().map(tri -> tri.sens().name()).orElse(null), vue.partage().portee().name(), equipe,
                vue.partage().equipeEventuelle().map(libelle).orElse(null),
                vue.appartientA(contexte.identifiantUtilisateur()), vue.modifieeA());
    }

    private static UUID cle(String identifiant) {
        try {
            return UUID.fromString(identifiant);
        } catch (IllegalArgumentException | NullPointerException malForme) {
            throw new RessourceIntrouvable("refus.application.rapport.vue-introuvable",
                    "Vue introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
    }
}
