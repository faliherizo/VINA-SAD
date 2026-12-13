package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Demande d'accès au portail par l'usager (US-650, ADR-0244)")
class DemandeDAccesAuPortailTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-12T15:00:00Z");
    private static final LocalDate NAISSANCE = LocalDate.of(1948, 5, 31);
    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();

    private static Usager fiche(String prenom, String nom, LocalDate naissance, String courriel) {
        return Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), nom, prenom,
                naissance, null, courriel), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent");
    }

    private static DemandeDAccesAuPortail.Saisie saisie(String prenom, String nom, String courriel) {
        return new DemandeDAccesAuPortail.Saisie(new IdentiteDeclaree(prenom, nom, NAISSANCE),
                new CourrielDeclare(courriel), LangueDeLInvitation.FRANCAIS);
    }

    private static DemandeDAccesAuPortail recue(String courriel) {
        return DemandeDAccesAuPortail.recevoir(new UUID(0x650, 1), ICI, saisie("Rita", "Tremblay", courriel),
                MAINTENANT, DelaiDesDemandesDAcces.parDefaut());
    }

    @Nested
    @DisplayName("réception")
    class Reception {

        @Test
        @DisplayName("en attente, à examiner, échéance au bout du délai")
        void enAttente() {
            DemandeDAccesAuPortail demande = recue("rita@exemple.invalid");

            assertThat(demande.identifiant()).isEqualTo(new UUID(0x650, 1));
            assertThat(demande.etablissement()).isEqualTo(ICI);
            assertThat(demande.saisie().langue()).isEqualTo(LangueDeLInvitation.FRANCAIS);
            assertThat(demande.reception()).isEqualTo(new DemandeDAccesAuPortail.Reception(MAINTENANT,
                    MAINTENANT.plus(Duration.ofDays(30))));
            assertThat(demande.suivi()).isEqualTo(new DemandeDAccesAuPortail.Suivi(EtatDeLaDemandeDAcces.EN_ATTENTE,
                    null, null));
            assertThat(demande.estAExaminer(MAINTENANT)).isTrue();
            assertThat(demande.estEnAttenteA(MAINTENANT.plus(Duration.ofDays(30)))).isFalse();
            assertThat(demande.estAExaminer(MAINTENANT.plus(Duration.ofDays(30)))).isFalse();
        }

        @Test
        @DisplayName("examinée une fois, elle ne l'est plus")
        void examinee() {
            DemandeDAccesAuPortail demande = recue("rita@exemple.invalid");
            demande.marquerExaminee(MAINTENANT);

            assertThat(demande.estAExaminer(MAINTENANT)).isFalse();
            assertThat(demande.suivi().examineeA()).isEqualTo(MAINTENANT);
            assertThat(demande.estEnAttenteA(MAINTENANT)).isTrue();
        }

        @Test
        @DisplayName("sans identifiant, établissement, saisie ou réception : refusée")
        void incomplete() {
            DemandeDAccesAuPortail.Saisie saisie = saisie("Rita", "Tremblay", "rita@exemple.invalid");
            DemandeDAccesAuPortail.Reception reception = new DemandeDAccesAuPortail.Reception(MAINTENANT, MAINTENANT);
            DemandeDAccesAuPortail.Suivi suivi = new DemandeDAccesAuPortail.Suivi(EtatDeLaDemandeDAcces.EN_ATTENTE,
                    null, null);
            assertThatThrownBy(() -> DemandeDAccesAuPortail.reconstituer(null, ICI, saisie, reception, suivi))
                    .isInstanceOf(DemandeDAccesInvalide.class);
            assertThatThrownBy(() -> DemandeDAccesAuPortail.reconstituer(UUID.randomUUID(), null, saisie, reception,
                    suivi)).isInstanceOf(DemandeDAccesInvalide.class);
            assertThatThrownBy(() -> DemandeDAccesAuPortail.reconstituer(UUID.randomUUID(), ICI, null, reception,
                    suivi)).isInstanceOf(DemandeDAccesInvalide.class);
            assertThatThrownBy(() -> DemandeDAccesAuPortail.reconstituer(UUID.randomUUID(), ICI, saisie, null,
                    suivi)).isInstanceOf(DemandeDAccesInvalide.class);
            assertThatThrownBy(() -> new DemandeDAccesAuPortail.Saisie(null, new CourrielDeclare("a@b.ca"),
                    LangueDeLInvitation.FRANCAIS)).isInstanceOf(DemandeDAccesInvalide.class);
            assertThatThrownBy(() -> new DemandeDAccesAuPortail.Saisie(saisie.identite(), null,
                    LangueDeLInvitation.FRANCAIS)).isInstanceOf(DemandeDAccesInvalide.class);
            assertThatThrownBy(() -> new DemandeDAccesAuPortail.Saisie(saisie.identite(), saisie.courriel(), null))
                    .isInstanceOf(DemandeDAccesInvalide.class);
            assertThatThrownBy(() -> new DemandeDAccesAuPortail.Reception(null, MAINTENANT))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new DemandeDAccesAuPortail.Reception(MAINTENANT, null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new DemandeDAccesAuPortail.Suivi(null, null, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("concordance")
    class Concordance {

        @Test
        @DisplayName("une seule fiche, noms normalisés et même courriel : elle concorde")
        void unique() {
            Usager rita = fiche("Rita", "Lévesque-Côté", NAISSANCE, " Rita@Exemple.invalid ");
            DemandeDAccesAuPortail demande = DemandeDAccesAuPortail.recevoir(UUID.randomUUID(), ICI,
                    saisie(" rita ", "levesque  cote", "rita@exemple.INVALID"), MAINTENANT,
                    DelaiDesDemandesDAcces.parDefaut());

            assertThat(demande.ficheConcordante(List.of(rita, fiche("Paul", "Lévesque-Côté", NAISSANCE, null))))
                    .contains(rita);
        }

        @Test
        @DisplayName("courriel différent, ou absent de la fiche : aucune concordance")
        void courrielDifferent() {
            assertThat(recue("autre@exemple.invalid").ficheConcordante(
                    List.of(fiche("Rita", "Tremblay", NAISSANCE, "rita@exemple.invalid")))).isEmpty();
            assertThat(recue("rita@exemple.invalid").ficheConcordante(
                    List.of(fiche("Rita", "Tremblay", NAISSANCE, null)))).isEmpty();
        }

        @Test
        @DisplayName("deux homonymes nés le même jour, ou personne : aucune concordance")
        void plusieursOuAucune() {
            Usager une = fiche("Rita", "Tremblay", NAISSANCE, "rita@exemple.invalid");
            Usager autre = fiche("RITA", "TREMBLAY", NAISSANCE, "rita@exemple.invalid");

            assertThat(recue("rita@exemple.invalid").ficheConcordante(List.of(une, autre))).isEmpty();
            assertThat(recue("rita@exemple.invalid").ficheConcordante(List.of())).isEmpty();
        }

        @Test
        @DisplayName("prénom, nom ou date qui diffèrent : aucune concordance")
        void identiteDifferente() {
            IdentiteDeclaree declaree = new IdentiteDeclaree("Rita", "Tremblay", NAISSANCE);

            assertThat(declaree.concordeAvec(fiche("Rita", "Tremblay", NAISSANCE, null))).isTrue();
            assertThat(declaree.concordeAvec(fiche("Rita", "Tremblay", NAISSANCE.plusDays(1), null))).isFalse();
            assertThat(declaree.concordeAvec(fiche("Rita", "Gagnon", NAISSANCE, null))).isFalse();
            assertThat(declaree.concordeAvec(fiche("Rite", "Tremblay", NAISSANCE, null))).isFalse();
        }

        @Test
        @DisplayName("la normalisation ôte accents, casse et séparateurs")
        void normalisation() {
            assertThat(IdentiteDeclaree.normaliser("  Éloïse  O’Brien-D'Amours ")).isEqualTo("eloise o brien d amours");
            assertThat(IdentiteDeclaree.normaliser(null)).isEmpty();
        }
    }

    @Nested
    @DisplayName("traitement")
    class Traitement {

        private final IdentifiantUsager usager = new IdentifiantUsager(new UUID(0x650, 2));

        @Test
        @DisplayName("acceptée : la fiche et l'auteur sont retenus")
        void acceptee() {
            DemandeDAccesAuPortail demande = recue("rita@exemple.invalid");
            demande.accepter(usager, "inf.julie", MAINTENANT);

            assertThat(demande.suivi().etat()).isEqualTo(EtatDeLaDemandeDAcces.ACCEPTEE);
            assertThat(demande.suivi().traitement()).isEqualTo(new DemandeDAccesAuPortail.Traitement(MAINTENANT,
                    "inf.julie", usager, null));
            assertThat(demande.estEnAttenteA(MAINTENANT)).isFalse();
        }

        @Test
        @DisplayName("rejetée : le motif est retenu")
        void rejetee() {
            DemandeDAccesAuPortail demande = recue("rita@exemple.invalid");
            demande.rejeter(new MotifDeRejet(" Aucun dossier à ce nom "), "inf.julie", MAINTENANT);

            assertThat(demande.suivi().etat()).isEqualTo(EtatDeLaDemandeDAcces.REJETEE);
            assertThat(demande.suivi().traitement().motif().texte()).isEqualTo("Aucun dossier à ce nom");
            assertThat(demande.suivi().traitement().usager()).isNull();
        }

        @Test
        @DisplayName("traitée ou échue, elle ne se traite plus")
        void plusEnAttente() {
            DemandeDAccesAuPortail traitee = recue("rita@exemple.invalid");
            traitee.accepter(usager, "inf.julie", MAINTENANT);
            DemandeDAccesAuPortail echue = recue("rita@exemple.invalid");
            Instant apres = MAINTENANT.plus(Duration.ofDays(31));
            MotifDeRejet motif = new MotifDeRejet("doublon");

            assertThatThrownBy(() -> traitee.rejeter(motif, "inf.julie", MAINTENANT))
                    .isInstanceOf(DemandeDAccesDejaTraitee.class)
                    .hasMessageContaining("n'est plus en attente");
            assertThatThrownBy(() -> echue.accepter(usager, "inf.julie", apres))
                    .isInstanceOf(DemandeDAccesDejaTraitee.class);
        }
    }

    @Nested
    @DisplayName("valeurs saisies")
    class Valeurs {

        @Test
        @DisplayName("identité incomplète ou trop longue : refusée")
        void identite() {
            String long101 = "x".repeat(101);
            assertThatThrownBy(() -> new IdentiteDeclaree(" ", "Tremblay", NAISSANCE))
                    .isInstanceOf(DemandeDAccesInvalide.class)
                    .hasMessageContaining("prénom, le nom et la date de naissance");
            assertThatThrownBy(() -> new IdentiteDeclaree("Rita", null, NAISSANCE))
                    .isInstanceOf(DemandeDAccesInvalide.class);
            assertThatThrownBy(() -> new IdentiteDeclaree(null, "Tremblay", NAISSANCE))
                    .isInstanceOf(DemandeDAccesInvalide.class);
            assertThatThrownBy(() -> new IdentiteDeclaree("Rita", "Tremblay", null))
                    .isInstanceOf(DemandeDAccesInvalide.class);
            assertThatThrownBy(() -> new IdentiteDeclaree(long101, "Tremblay", NAISSANCE))
                    .isInstanceOf(DemandeDAccesInvalide.class);
            assertThat(new IdentiteDeclaree("x".repeat(100), " Tremblay ", NAISSANCE).nom()).isEqualTo("Tremblay");
        }

        @Test
        @DisplayName("courriel mal formé ou trop long : refusé")
        void courriel() {
            assertThatThrownBy(() -> new CourrielDeclare("pas-un-courriel"))
                    .isInstanceOf(DemandeDAccesInvalide.class).hasMessageContaining("adresse valide");
            assertThatThrownBy(() -> new CourrielDeclare(null)).isInstanceOf(DemandeDAccesInvalide.class);
            assertThatThrownBy(() -> new CourrielDeclare("a@" + "b".repeat(250) + ".ca"))
                    .isInstanceOf(DemandeDAccesInvalide.class);
            assertThat(new CourrielDeclare(" rita@exemple.ca ").valeur()).isEqualTo("rita@exemple.ca");
            assertThat(new CourrielDeclare("rita@exemple.ca").estCeluiDe(Optional.empty())).isFalse();
        }

        @Test
        @DisplayName("motif de rejet vide ou trop long : refusé")
        void motif() {
            assertThatThrownBy(() -> new MotifDeRejet(null)).isInstanceOf(DemandeDAccesInvalide.class)
                    .hasMessageContaining("500");
            assertThatThrownBy(() -> new MotifDeRejet("  ")).isInstanceOf(DemandeDAccesInvalide.class);
            assertThatThrownBy(() -> new MotifDeRejet("x".repeat(501))).isInstanceOf(DemandeDAccesInvalide.class);
            assertThat(new MotifDeRejet("x".repeat(500)).texte()).hasSize(500);
        }

        @Test
        @DisplayName("délai de 1 à 365 jours, 30 par défaut")
        void delai() {
            assertThat(DelaiDesDemandesDAcces.parDefaut().duree()).isEqualTo(Duration.ofDays(30));
            assertThat(new DelaiDesDemandesDAcces(1).jours()).isEqualTo(1);
            assertThat(new DelaiDesDemandesDAcces(365).jours()).isEqualTo(365);
            assertThatThrownBy(() -> new DelaiDesDemandesDAcces(0)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("365");
            assertThatThrownBy(() -> new DelaiDesDemandesDAcces(366)).isInstanceOf(DemandeDAccesInvalide.class);
        }

        @Test
        @DisplayName("introuvable : la même réponse ici et ailleurs")
        void introuvable() {
            assertThat(new DemandeDAccesIntrouvable()).hasMessage("Demande d'accès introuvable.");
        }

        @Test
        @DisplayName("le lien d'une demande voyage sans code")
        void parts() {
            assertThat(PartDeLInvitation.LIEN.estUnLien()).isTrue();
            assertThat(PartDeLInvitation.LIEN_SANS_CODE.estUnLien()).isTrue();
            assertThat(PartDeLInvitation.CODE.estUnLien()).isFalse();
            assertThat(PartDeLInvitation.AVIS_DE_FUSION.estUnLien()).isFalse();
            assertThat(EtatDeLaDemandeDAcces.valueOf("REJETEE")).isEqualTo(EtatDeLaDemandeDAcces.REJETEE);
        }
    }
}
