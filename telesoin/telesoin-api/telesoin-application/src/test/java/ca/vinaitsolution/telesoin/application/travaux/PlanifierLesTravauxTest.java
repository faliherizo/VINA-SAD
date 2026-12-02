package ca.vinaitsolution.telesoin.application.travaux;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RefusMotive;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.ContactDEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.ContactsDeLEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.travaux.AvisTropTardif;
import ca.vinaitsolution.telesoin.domain.travaux.CalendrierOuvrable;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EtatDeLaFenetre;
import ca.vinaitsolution.telesoin.domain.travaux.ExclusionsDuMois;
import ca.vinaitsolution.telesoin.domain.travaux.IssueDeLAvis;
import ca.vinaitsolution.telesoin.domain.travaux.NatureDeLAvis;
import ca.vinaitsolution.telesoin.domain.travaux.PolitiqueDesTravaux;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-586 (Devis 14.8, 17.1, 13.8; ADR-0187) — l'exploitation planifie, annonce et annule des travaux. */
@DisplayName("Travaux planifiés et avis aux établissements (US-586)")
class PlanifierLesTravauxTest {

    private static final ZoneId MONTREAL = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = a("2027-01-04T10:00");
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement GASPESIE = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantEtablissement ABITIBI = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final IdentifiantEtablissement CLOTURE = new IdentifiantEtablissement("SQ-FIN");
    private static final ContexteAutorisation EXPLOITATION = new ContexteAutorisation("exploitant", CAPITALE,
            Set.of(), Set.of(Role.ROLE_TS_SUPER_ADMIN));
    private static final ContexteAutorisation ADMINISTRATION = new ContexteAutorisation("admin", CAPITALE,
            Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION));

    private final DepotsEnMemoire.Etablissements registre = new DepotsEnMemoire.Etablissements();
    private final TravauxEnMemoire.Fenetres fenetres = new TravauxEnMemoire.Fenetres();
    private final TravauxEnMemoire.Avis avis = new TravauxEnMemoire.Avis();
    private final TravauxEnMemoire.Contacts contacts = new TravauxEnMemoire.Contacts();
    private final PolitiqueDesTravaux politique = new PolitiqueDesTravaux(new CalendrierOuvrable(MONTREAL, Set.of()));

    PlanifierLesTravauxTest() {
        registre.enregistrer(Etablissement.inscrire(CAPITALE, "Capitale-Nationale", "exploitant", MAINTENANT));
        registre.enregistrer(Etablissement.inscrire(GASPESIE, "Gaspésie", "exploitant", MAINTENANT));
        registre.enregistrer(Etablissement.preparer(ABITIBI, "Abitibi", "exploitant", MAINTENANT));
        registre.enregistrer(Etablissement.inscrire(CLOTURE, "Fermé", "exploitant", MAINTENANT).engagerLaCloture()
                .cloturer());
        contacts.enregistrer(new ContactsDeLEtablissement(CAPITALE, List.of(
                new ContactDEtablissement("Contrat", "Line Arsenault", "line@sante.quebec", null),
                new ContactDEtablissement("Technique", "Paul Roy", "paul@sante.quebec", null))));
        contacts.enregistrer(new ContactsDeLEtablissement(ABITIBI, List.of(
                new ContactDEtablissement("Contrat", "Marc Côté", "refuse@sante.quebec", null))));
    }

    private PlanifierLesTravaux travaux(TravauxEnMemoire.Courrier courrier, Instant maintenant) {
        Clock horloge = Clock.fixed(maintenant, ZoneOffset.UTC);
        return new PlanifierLesTravaux(new PlanifierLesTravaux.Regles(fenetres, registre, politique, avis),
                new AviserLesEtablissements(new AviserLesEtablissements.Sources(registre, contacts), courrier, avis,
                        horloge), horloge, UUID::randomUUID);
    }

    private PlanifierLesTravaux travaux() {
        return travaux(new TravauxEnMemoire.Courrier(true, Set.of("refuse@sante.quebec")), MAINTENANT);
    }

    private static PlanifierLesTravaux.Saisie saisie(boolean touteLaPlateforme, Set<String> etablissements,
                                                     String debut, String fin) {
        return new PlanifierLesTravaux.Saisie(EnvironnementDesTravaux.PRODUCTION, a(debut), a(fin), touteLaPlateforme,
                etablissements, "Mise à niveau de PostgreSQL", "PostgreSQL upgrade", false, true);
    }

    private static Instant a(String local) {
        return LocalDateTime.parse(local).atZone(MONTREAL).toInstant();
    }

    @Test
    @DisplayName("toute la plateforme : chaque établissement non clôturé est avisé, chaque envoi laisse sa trace")
    void annonceATouteLaPlateforme() {
        TravauxEnMemoire.Courrier courrier = new TravauxEnMemoire.Courrier(true, Set.of("refuse@sante.quebec"));
        VueFenetreDeTravaux vue = travaux(courrier, MAINTENANT).planifier(EXPLOITATION,
                saisie(true, null, "2027-02-16T01:00", "2027-02-16T03:00"));

        assertThat(vue.etat()).isEqualTo(EtatDeLaFenetre.PLANIFIEE);
        assertThat(vue.touteLaPlateforme()).isTrue();
        assertThat(vue.etablissements()).isEmpty();
        assertThat(vue.dureeEnMinutes()).isEqualTo(120);
        assertThat(vue.motifEnAnglais()).isEqualTo("PostgreSQL upgrade");
        assertThat(vue.annonceePar()).isEqualTo("exploitant");
        assertThat(vue.annonceeA()).isEqualTo(MAINTENANT);
        assertThat(vue.annuleePar()).isNull();
        assertThat(vue.avis()).isEqualTo(new VueFenetreDeTravaux.VueDesAvis(2, 1, 0, List.of("SQ-GIM")));
        assertThat(courrier.envoyes).extracting(message -> message.destinataire().nomDeLEtablissement())
                .containsOnly("Capitale-Nationale");
        assertThat(avis.consignes).extracting(AvisDeTravaux -> AvisDeTravaux.etablissement().code())
                .doesNotContain("SQ-FIN");
        assertThat(travaux().lister(EXPLOITATION).fenetres()).containsExactly(vue);
    }

    @Test
    @DisplayName("sans relais, l'avis est consigné comme non tenté")
    void sansRelais() {
        VueFenetreDeTravaux vue = travaux(new TravauxEnMemoire.Courrier(false, Set.of()), MAINTENANT)
                .planifier(EXPLOITATION, saisie(false, Set.of("sq-cn"), "2027-02-16T01:00", "2027-02-16T03:00"));
        assertThat(vue.etablissements()).containsExactly("SQ-CN");
        assertThat(vue.avis()).isEqualTo(new VueFenetreDeTravaux.VueDesAvis(0, 0, 2, List.of()));
    }

    @Test
    @DisplayName("un établissement inconnu, un avis trop tardif ou une portée vide sont refusés, sans rien inscrire")
    void refus() {
        assertThatThrownBy(() -> travaux().planifier(EXPLOITATION,
                saisie(false, Set.of("SQ-XX"), "2027-02-16T01:00", "2027-02-16T03:00")))
                .isInstanceOf(RessourceIntrouvable.class)
                .satisfies(refus -> assertThat(((RefusMotive) refus).motif().orElseThrow().cle())
                        .isEqualTo("refus.application.travaux.etablissement-introuvable"));
        assertThatThrownBy(() -> travaux().planifier(EXPLOITATION,
                saisie(true, null, "2027-02-15T01:00", "2027-02-15T03:00"))).isInstanceOf(AvisTropTardif.class);
        assertThatThrownBy(() -> travaux().planifier(EXPLOITATION,
                saisie(false, null, "2027-02-16T01:00", "2027-02-16T03:00")))
                .satisfies(refus -> assertThat(((RefusMotive) refus).motif().orElseThrow().cle())
                        .isEqualTo("refus.domaine.travaux.portee-vide"));
        assertThat(fenetres.toutes()).isEmpty();
        assertThat(avis.consignes).isEmpty();
    }

    @Test
    @DisplayName("l'annulation est annoncée aux mêmes établissements; elle ne vaut qu'une fois")
    void annulation() {
        VueFenetreDeTravaux vue = travaux().planifier(EXPLOITATION,
                saisie(false, Set.of("SQ-CN", "SQ-GIM"), "2027-02-16T01:00", "2027-02-16T03:00"));
        VueFenetreDeTravaux annulee = travaux(new TravauxEnMemoire.Courrier(true, Set.of()), a("2027-01-10T09:00"))
                .annuler(EXPLOITATION, vue.identifiant());

        assertThat(annulee.etat()).isEqualTo(EtatDeLaFenetre.ANNULEE);
        assertThat(annulee.annuleePar()).isEqualTo("exploitant");
        assertThat(annulee.annuleeA()).isEqualTo(a("2027-01-10T09:00"));
        assertThat(annulee.avis()).as("le décompte est celui de l'annonce").isEqualTo(vue.avis());
        assertThat(avis.consignes.stream().filter(un -> un.nature() == NatureDeLAvis.ANNULATION))
                .extracting(un -> un.envoi().issue())
                .containsExactlyInAnyOrder(IssueDeLAvis.REMIS, IssueDeLAvis.REMIS, IssueDeLAvis.SANS_CONTACT);
        assertThatThrownBy(() -> travaux().annuler(EXPLOITATION, vue.identifiant()))
                .satisfies(refus -> assertThat(((RefusMotive) refus).motif().orElseThrow().cle())
                        .isEqualTo("refus.domaine.travaux.deja-annulee"));
        assertThatThrownBy(() -> travaux().annuler(EXPLOITATION, UUID.randomUUID()))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("réservé à l'exploitation; chaque geste est un acte journalisé")
    void exploitationSeulement() throws NoSuchMethodException {
        assertThatThrownBy(() -> travaux().lister(ADMINISTRATION)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> travaux().planifier(ADMINISTRATION, saisie(true, null, "2027-02-16T01:00",
                "2027-02-16T03:00"))).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> travaux().annuler(ADMINISTRATION, UUID.randomUUID()))
                .isInstanceOf(AccesRefuse.class);
        assertThat(PlanifierLesTravaux.class.getMethod("planifier", ContexteAutorisation.class,
                PlanifierLesTravaux.Saisie.class).getAnnotation(Journalise.class).value())
                .isEqualTo(ActeJournalise.PLANIFIER_DES_TRAVAUX);
        assertThat(PlanifierLesTravaux.class.getMethod("annuler", ContexteAutorisation.class, UUID.class)
                .getAnnotation(Journalise.class).value()).isEqualTo(ActeJournalise.ANNULER_DES_TRAVAUX);
    }

    @Test
    @DisplayName("les règles en vigueur accompagnent la liste")
    void regles() {
        assertThat(travaux().lister(EXPLOITATION).regles())
                .isEqualTo(new PlanifierLesTravaux.VueDesRegles(20, 30, 7, 240, 720));
    }

    @Test
    @DisplayName("les exclusions du mois, pour l'exploitation seulement")
    void exclusions() {
        travaux().planifier(EXPLOITATION, saisie(true, null, "2027-02-16T01:00", "2027-02-16T03:00"));
        ConsulterLesExclusionsDeDisponibilite consulter = new ConsulterLesExclusionsDeDisponibilite(fenetres,
                politique);
        ExclusionsDuMois fevrier = consulter.consulter(EXPLOITATION, EnvironnementDesTravaux.PRODUCTION,
                YearMonth.parse("2027-02"));
        assertThat(fevrier.minutesExclues()).isEqualTo(120);
        assertThatThrownBy(() -> consulter.consulter(ADMINISTRATION, EnvironnementDesTravaux.PRODUCTION,
                YearMonth.parse("2027-02"))).isInstanceOf(AccesRefuse.class);
    }
}
