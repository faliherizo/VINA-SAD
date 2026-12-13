package ca.vinaitsolution.telesoin.domain.usager;

import static ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise.COURRIEL;
import static ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise.EN_PERSONNE;
import static ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise.LETTRE;
import static ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise.TEXTO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Coordonnées de remise : seulement celles de la fiche (US-644, ADR-0244)")
class CoordonneesDeRemiseTest {

    private static final CoordonneesDeRemise COMPLETES = new CoordonneesDeRemise(NatureDInvitation.USAGER,
            Optional.of(" rita@exemple.invalid "), Optional.of("418 555-0142"));
    private static final CoordonneesDeRemise AUCUNE = new CoordonneesDeRemise(NatureDInvitation.USAGER,
            Optional.of("  "), null);

    private static String cle(Throwable refus) {
        return ((CoordonneeDeRemiseAbsente) refus).motif().map(MotifDeRefus::cle).orElseThrow();
    }

    @Test
    @DisplayName("le courriel et le téléphone de la fiche, rognés, sont les seuls destinataires possibles")
    void destinataires() {
        assertThat(COMPLETES.destinataire(COURRIEL)).isEqualTo("rita@exemple.invalid");
        assertThat(COMPLETES.destinataire(TEXTO)).isEqualTo("418 555-0142");
        assertThatCode(() -> COMPLETES.exigerPour(new RemiseDeLInvitation(COURRIEL, TEXTO))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("un courriel vide ou un téléphone absent sont refusés pour leur canal, avec leur clé")
    void absentes() {
        assertThat(AUCUNE.courriel()).isEmpty();
        assertThat(AUCUNE.telephone()).isEmpty();
        assertThatThrownBy(() -> AUCUNE.exigerPour(new RemiseDeLInvitation(COURRIEL, EN_PERSONNE)))
                .satisfies(refus -> assertThat(cle(refus))
                        .isEqualTo("refus.domaine.usager.remise-sans-courriel-a-la-fiche"));
        assertThatThrownBy(() -> AUCUNE.exigerPour(new RemiseDeLInvitation(TEXTO, LETTRE)))
                .satisfies(refus -> assertThat(cle(refus))
                        .isEqualTo("refus.domaine.usager.remise-sans-telephone-a-la-fiche"));
    }

    @Test
    @DisplayName("le code par texto exige le téléphone, même quand le courriel du lien est là")
    void codeParTexto() {
        CoordonneesDeRemise courrielSeul = new CoordonneesDeRemise(NatureDInvitation.USAGER,
                Optional.of("rita@exemple.invalid"), Optional.empty());

        assertThatThrownBy(() -> courrielSeul.exigerPour(new RemiseDeLInvitation(COURRIEL, TEXTO)))
                .isInstanceOf(CoordonneeDeRemiseAbsente.class);
    }

    @Test
    @DisplayName("la remise en main propre n'exige aucune coordonnée")
    void enMainPropre() {
        assertThatCode(() -> AUCUNE.exigerPour(RemiseDeLInvitation.enMainPropre(LETTRE))).doesNotThrowAnyException();
        assertThatCode(() -> CoordonneesDeRemise.duProche().exigerPour(RemiseDeLInvitation.enMainPropre(EN_PERSONNE)))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("un proche reçoit son invitation en main propre : la fiche de l'usager ne porte pas ses coordonnées")
    void proche() {
        assertThatThrownBy(() -> CoordonneesDeRemise.duProche().exigerPour(new RemiseDeLInvitation(TEXTO, LETTRE)))
                .satisfies(refus -> assertThat(cle(refus))
                        .isEqualTo("refus.domaine.usager.remise-du-proche-en-main-propre"));
    }

    @Test
    @DisplayName("les coordonnées viennent de la fiche de l'usager")
    void deLaFiche() {
        Usager rita = Usager.inscrire(IdentifiantEtablissement.capitaleNationale(), new Usager.Identite(
                new NumeroAssuranceMaladie("TREL48531216"), "Tremblay", "Rita", LocalDate.of(1948, 5, 31),
                "418 555-0142", "rita@exemple.invalid"), SourceUsager.SAISIE_MANUELLE,
                Instant.parse("2026-12-01T00:00:00Z"), "agent");

        CoordonneesDeRemise coordonnees = CoordonneesDeRemise.deLaFiche(rita);

        assertThat(coordonnees.nature()).isEqualTo(NatureDInvitation.USAGER);
        assertThat(coordonnees.courriel()).contains("rita@exemple.invalid");
        assertThat(coordonnees.telephone()).contains("418 555-0142");
    }
}
