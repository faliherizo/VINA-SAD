package ca.vinaitsolution.telesoin.domain.bdd.intervention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritUtilise;
import ca.vinaitsolution.telesoin.domain.intervention.VersionDeGabarit;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Gabarits de note au cycle des formulaires » (US-615, CE-01 à CE-08). Les instants sont fixes : le
 * domaine ne lit aucune horloge.
 */
public class EtapesDuCycleDesGabaritsDeNote {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement AILLEURS = new IdentifiantEtablissement("SQ-BSL");
    private static final IdentifiantUsager USAGER = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final Instant JOUR = Instant.parse("2026-12-11T00:00:00Z");
    private static final SituationDeSaisie INFIRMIERE_A_DOMICILE = new SituationDeSaisie(Optional.of("INFIRMIERE"),
            Set.of(), Set.of(), Set.of(), Optional.empty(), Optional.of("DOMICILE"));

    private GabaritDeNote version1;
    private GabaritDeNote version2;
    private BrouillonDeNote brouillon;
    private final List<RetraitDeVersion> retraits = new ArrayList<>();
    private Throwable refus;

    private static Instant a(String heure) {
        String[] parties = heure.split(":");
        return JOUR.plus(Duration.ofHours(Integer.parseInt(parties[0])))
                .plus(Duration.ofMinutes(Integer.parseInt(parties[1])));
    }

    private static Instant lendemain(String heure) {
        return a(heure).plus(Duration.ofDays(1));
    }

    @Etantdonné("le gabarit {string} en version 1, ciblé sur la profession {string} et le contexte {string}")
    public void gabarit(String code, String profession, String contexte) {
        version1 = GabaritDeNote.definir(UUID.randomUUID(), ICI, code, new GabaritDeNote.Definition("Visite SAD",
                null, "Constat :", new Applicabilite(Set.of(profession), Set.of(), Set.of(), Set.of(), Set.of(),
                Set.of(contexte)), true), Optional.empty(), "pilote", a("08:00"));
    }

    @Etantdonné("la version publiée est retirée à {word}, effective aussitôt, motif {string}")
    public void retirerAussitot(String heure, String motif) {
        retirer(version1, null, heure, motif);
    }

    @Quand("la version publiée est retirée à {word}, effective le lendemain à {word}, motif {string}")
    public void retirerLeLendemain(String heure, String effectif, String motif) {
        retirer(version1, lendemain(effectif), heure, motif);
    }

    @Quand("la version publiée est retirée à {word}, effective à {word}, motif {string}")
    public void retirerA(String heure, String effectif, String motif) {
        retirer(version1, a(effectif), heure, motif);
    }

    @Quand("la version publiée est retirée à {word}, effective aussitôt, sans motif")
    public void retirerSansMotif(String heure) {
        retirer(version1, null, heure, " ");
    }

    @Etantdonné("la version 2 est publiée à {word}")
    public void publierLaVersion2(String heure) {
        version2 = GabaritDeNote.definir(UUID.randomUUID(), ICI, version1.code(), new GabaritDeNote.Definition(
                "Visite SAD", null, "Constat révisé :", version1.applicabilite(), true), Optional.of(version1),
                "pilote", a(heure));
    }

    @Quand("un brouillon est ouvert depuis la version 2")
    public void ouvrirDepuisLaVersion2() {
        brouillon = BrouillonDeNote.ouvrir(new BrouillonDeNote.Ouverture(UUID.randomUUID(), ICI, USAGER, "inf.a",
                version2.utilise(), a("10:45")), version2.amorce());
    }

    @Quand("la version 2 est retirée à {word}, effective aussitôt, motif {string}")
    public void retirerLaVersion2(String heure, String motif) {
        retirer(version2, null, heure, motif);
    }

    @Quand("un autre établissement consigne le retrait de {string} version {int} à {word}")
    public void retraitAilleurs(String code, int version, String heure) {
        retraits.add(new RetraitDeVersion(code, version, AILLEURS, a(heure), a(heure), "pilote.bsl", "Ailleurs"));
    }

    @Quand("on cite le gabarit {string} en version {int}")
    public void citer(String code, int version) {
        refus = catchThrowable(() -> new GabaritUtilise(code, version));
    }

    @Alors("à {word} la version n'est pas proposée, motif {string}")
    public void nonProposee(String heure, String motif) {
        assertThat(version1.motifsDeNonProposition(INFIRMIERE_A_DOMICILE, retraits, a(heure))).containsExactly(motif);
    }

    @Alors("le lendemain à {word} la version n'est pas proposée, motif {string}")
    public void nonProposeeLeLendemain(String heure, String motif) {
        assertThat(version1.motifsDeNonProposition(INFIRMIERE_A_DOMICILE, retraits, lendemain(heure)))
                .containsExactly(motif);
    }

    @Alors("à {word} la version est proposée")
    public void proposee(String heure) {
        assertThat(version1.estProposeA(INFIRMIERE_A_DOMICILE, retraits, a(heure))).isTrue();
    }

    @Alors("à {word} l'état de la version est {string}")
    public void etat(String heure, String etat) {
        assertThat(VersionDeGabarit.parmi(version1, retraits).etatA(a(heure)).name()).isEqualTo(etat);
    }

    @Alors("le lendemain à {word} l'état de la version est {string}")
    public void etatLeLendemain(String heure, String etat) {
        assertThat(VersionDeGabarit.parmi(version1, retraits).etatA(lendemain(heure)).name()).isEqualTo(etat);
    }

    @Alors("le retrait porte le motif {string}, l'auteur {string} et l'instant {word}")
    public void retraitConsigne(String motif, String auteur, String heure) {
        RetraitDeVersion retrait = retraits.getFirst();
        assertThat(retrait.motif()).isEqualTo(motif);
        assertThat(retrait.auteur()).isEqualTo(auteur);
        assertThat(retrait.consigneA()).isEqualTo(a(heure));
        assertThat(retrait.effectifA()).isEqualTo(a(heure));
        assertThat(retrait.vise(version1.code(), 1)).isTrue();
    }

    @Alors("le retrait est refusé : {string}")
    public void retraitRefuse(String extrait) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(extrait);
        assertThat(retraits).isEmpty();
    }

    @Alors("à {word} la version 2 est proposée, état {string}")
    public void version2Proposee(String heure, String etat) {
        assertThat(version2.version()).isEqualTo(2);
        assertThat(version2.estProposeA(INFIRMIERE_A_DOMICILE, retraits, a(heure))).isTrue();
        assertThat(VersionDeGabarit.parmi(version2, retraits).etatA(a(heure)).name()).isEqualTo(etat);
    }

    @Alors("à {word} la version 1 est dans l'état {string}")
    public void version1Etat(String heure, String etat) {
        assertThat(VersionDeGabarit.parmi(version1, retraits).etatA(a(heure)).name()).isEqualTo(etat);
    }

    @Alors("le brouillon cite le gabarit {string} en version {int}")
    public void brouillonCite(String code, int version) {
        assertThat(brouillon.gabarit()).contains(new GabaritUtilise(code, version));
        assertThat(version2.motifsDeNonProposition(INFIRMIERE_A_DOMICILE, retraits, a("11:00")))
                .containsExactly("gabarit retiré");
    }

    @Alors("le brouillon garde le texte de la version 2")
    public void brouillonGardeLeTexte() {
        assertThat(brouillon.contenu().texte()).isEqualTo("Constat révisé :");
    }

    @Alors("aucun retrait n'est retenu pour la version")
    public void aucunRetrait() {
        assertThat(version1.retraitParmi(retraits)).isEmpty();
        assertThat(VersionDeGabarit.parmi(version1, retraits).retrait()).isEmpty();
    }

    @Alors("la citation est refusée")
    public void citationRefusee() {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class);
    }

    private void retirer(GabaritDeNote version, Instant effectifA, String heure, String motif) {
        refus = catchThrowable(() -> retraits.add(version.retirer(effectifA, "pilote", motif, a(heure))));
    }
}
