package ca.vinaitsolution.telesoin.application.bdd.partenaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes;
import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes.CommandeRegles;
import ca.vinaitsolution.telesoin.application.partenaire.AdministrerLesReglesDesTypes.VueType;
import ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.PlageDAcces;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Règles et accès propres à chaque type de prestataire » (US-534, CE-01 à CE-09), sur les cas
 * d'utilisation et des doubles en mémoire (ADR-0141).
 */
public class EtapesDesReglesParType {

    private static final EnumSet<FonctionDuPortail> TOUTES = EnumSet.allOf(FonctionDuPortail.class);

    private final MondeDesPartenaires monde = new MondeDesPartenaires();
    private final AdministrerLesReglesDesTypes administrer = new AdministrerLesReglesDesTypes(monde.sources,
            contexte -> List.of());
    private UUID partenaire;
    private Mandat mandat;
    private RuntimeException refus;
    private List<?> orientations;

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException leRefus) {
            refus = leRefus;
        }
    }

    private static ContexteAutorisation admin() {
        return new ContexteAutorisation("admin", MondeDesPartenaires.ICI, Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION),
                Set.of("partenaires.regles.administrer"));
    }

    private String typeNonRegle() {
        return monde.valeur(ReferentielsDesPartenaires.TYPE, "FERME").toString();
    }

    private void reglerLEesad(Set<FonctionDuPortail> fonctions, boolean secondFacteur, List<PlageDAcces> plages,
                              Optional<Integer> duree, Optional<Integer> comptes) {
        monde.regler("EESAD", new ReglesDuTypeDePartenaire(fonctions, Set.of(), Set.of(), Set.of(), duree,
                secondFacteur, plages, comptes, true));
    }

    private static List<PlageDAcces> touteHeure() {
        return MondeDesPartenaires.reglesOuvertes(Set.of()).plages();
    }

    @Etantdonné("un partenaire au répertoire d'un type que l'établissement n'a pas réglé")
    public void partenaireNonRegle() {
        partenaire = monde.partenaireAvecEntente("Ressource des Îles", "FERME");
    }

    @Quand("l'administration rattache un compte à ce partenaire")
    public void rattacheUnCompte() {
        tenter(() -> monde.rattacher(partenaire, "ri.paul"));
    }

    @Etantdonné("Julie au portail de l'EÉSAD, sans second facteur")
    public void julieAuPortail() {
        partenaire = monde.partenaireAvecEntente("EÉSAD de la Côte", "EESAD");
        monde.rattacher(partenaire, MondeDesPartenaires.JULIE);
    }

    @Etantdonné("Julie au portail de l'EÉSAD, avec un mandat sur la demande de Louise")
    public void julieAvecUnMandat() {
        julieAuPortail();
        monde.portail.repondre(MondeDesPartenaires.duPartenaire(MondeDesPartenaires.JULIE),
                monde.orienter(monde.demande(monde.louise, null), partenaire).identifiant().toString(), "ACCEPTEE",
                null);
        mandat = monde.mandats.duPartenaire(MondeDesPartenaires.pilote(), partenaire).getFirst();
    }

    @Etantdonné("Julie au portail de l'EÉSAD, et une demande de Louise qui lui est orientée")
    public void julieAvecUneOrientation() {
        julieAuPortail();
        monde.orienter(monde.demande(monde.louise, null), partenaire);
    }

    @Etantdonné("des règles de l'EÉSAD qui n'ouvrent que les orientations")
    public void seulementLesOrientations() {
        reglerLEesad(EnumSet.of(FonctionDuPortail.ORIENTATIONS), false, touteHeure(), Optional.empty(),
                Optional.empty());
    }

    @Etantdonné("des règles de l'EÉSAD qui ne montrent aucun renseignement du dossier")
    public void aucunRenseignement() {
        reglerLEesad(TOUTES, false, touteHeure(), Optional.empty(), Optional.empty());
    }

    @Etantdonné("des règles de l'EÉSAD qui exigent un second facteur")
    public void secondFacteur() {
        reglerLEesad(TOUTES, true, touteHeure(), Optional.empty(), Optional.empty());
    }

    @Etantdonné("des règles de l'EÉSAD qui n'ouvrent le portail que le week-end")
    public void weekEnd() {
        reglerLEesad(TOUTES, false, List.of(new PlageDAcces(EnumSet.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
                LocalTime.MIDNIGHT, LocalTime.of(23, 59))), Optional.empty(), Optional.empty());
    }

    @Etantdonné("des règles de l'EÉSAD qui limitent un mandat à {int} jours")
    public void dureeMaximale(int jours) {
        reglerLEesad(TOUTES, false, touteHeure(), Optional.of(jours), Optional.empty());
    }

    @Etantdonné("des règles de l'EÉSAD qui n'admettent qu'un compte")
    public void unSeulCompte() {
        reglerLEesad(TOUTES, false, touteHeure(), Optional.empty(), Optional.of(1));
    }

    @Etantdonné("{int} jours passés depuis l'acceptation")
    public void joursPasses(int jours) {
        monde.avancer(Duration.ofDays(jours));
    }

    @Quand("Julie écrit à l'établissement sur ce mandat")
    public void julieEcrit() {
        tenter(() -> monde.portail.ecrire(MondeDesPartenaires.duPartenaire(MondeDesPartenaires.JULIE),
                mandat.identifiant().toString(), "Visite faite"));
    }

    @Quand("Julie consulte son portail réglé")
    public void julieConsulte() {
        tenter(() -> orientations = monde.portail.consulter(MondeDesPartenaires.duPartenaire(MondeDesPartenaires.JULIE))
                .orientations());
    }

    @Quand("l'administration rattache un second compte à l'EÉSAD")
    public void secondCompte() {
        tenter(() -> monde.rattacher(partenaire, "eesad.marc"));
    }

    @Quand("l'administration publie les règles du type non réglé, motif {string}")
    public void publier(String motif) {
        administrer.publier(admin(), typeNonRegle(), commande(motif));
    }

    private static CommandeRegles commande(String motif) {
        return new CommandeRegles(List.of("ORIENTATIONS"), List.of(), List.of(), List.of(), 90, true, List.of(), 2,
                true, motif);
    }

    @Quand("le pilotage consulte les règles par type")
    public void pilotageConsulte() {
        tenter(() -> administrer.consulter(MondeDesPartenaires.pilote()));
    }

    @Alors("côté règles, le geste est refusé par {string}")
    public void refusePar(String message) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(message);
    }

    @Alors("côté règles, l'accès est refusé en nommant {string}")
    public void accesRefuseEnNommant(String message) {
        assertThat(refus).isInstanceOf(AccesRefuse.class).hasMessageContaining(message);
    }

    @Alors("côté règles, l'accès est refusé")
    public void accesRefuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("l'orientation y paraît sans le nom, l'objet ni le motif, avec son service")
    public void orientationRetenue() {
        assertThat(refus).isNull();
        assertThat(orientations).singleElement().satisfies(une -> {
            var vue = (ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueOrientationRecue) une;
            assertThat(vue.nomUsager()).doesNotContain("Tremblay");
            assertThat(vue.objet()).isNull();
            assertThat(vue.motif()).isNull();
            assertThat(vue.service().libelle()).isEqualTo("Aide à domicile");
        });
    }

    @Alors("ce type a la version 1 de ses règles, signée par l'administration, motif {string}")
    public void versionUne(String motif) {
        VueType type = administrer.consulter(admin()).types().stream()
                .filter(un -> un.type().identifiant().equals(typeNonRegle())).findFirst().orElseThrow();
        assertThat(type.regle()).isTrue();
        assertThat(type.version().numero()).isEqualTo(1);
        assertThat(type.version().par()).isEqualTo("admin");
        assertThat(type.version().motif()).isEqualTo(motif);
        assertThat(administrer.versions(admin(), typeNonRegle())).hasSize(1);
    }

    @Alors("republier les mêmes règles est refusé par {string}")
    public void republier(String message) {
        tenter(() -> administrer.publier(admin(), typeNonRegle(), commande("Encore")));
        refusePar(message);
    }
}
