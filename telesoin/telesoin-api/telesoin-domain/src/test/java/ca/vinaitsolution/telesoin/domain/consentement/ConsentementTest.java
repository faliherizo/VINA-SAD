package ca.vinaitsolution.telesoin.domain.consentement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.communication.RoleCorrespondant;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Consentement")
class ConsentementTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement ETABLISSEMENT =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant OCTROI = Instant.parse("2027-10-01T10:00:00Z");

    private Consentement consentement(PorteeConsentement portee) {
        return Consentement.accorder(USAGER, ETABLISSEMENT,
                new Consentement.Beneficiaire("proche.roy", TypesDeBeneficiaireDEssai.PROCHE_AIDANT, portee),
                OCTROI, "inf.tremblay");
    }

    @Test
    @DisplayName("refuse une portée qui n'accorde rien")
    void refuseUnePorteeVide() {
        assertThatThrownBy(() -> new PorteeConsentement(false, false, false))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("au moins une permission");
    }

    @Test
    @DisplayName("n'est pas actif avant la date d'octroi")
    void pasActifAvantLOctroi() {
        Consentement consentement = consentement(PorteeConsentement.soutienComplet());

        assertThat(consentement.estActifA(OCTROI.minus(Duration.ofDays(1)))).isFalse();
        assertThat(consentement.estActifA(OCTROI)).isTrue();
    }

    @Test
    @DisplayName("la révocation prend effet à son horodatage, et l'octroi reste consultable")
    void laRevocationPrendEffet() {
        Consentement consentement = consentement(PorteeConsentement.soutienComplet());
        Instant revocation = OCTROI.plus(Duration.ofDays(20));
        consentement.revoquer("Retrait demandé par l'usager", revocation);

        assertThat(consentement.estActifA(revocation.minusSeconds(1))).isTrue();
        assertThat(consentement.estActifA(revocation)).isFalse();
        assertThat(consentement.accordeA()).isEqualTo(OCTROI);
        assertThat(consentement.revoqueA()).contains(revocation);
        assertThat(consentement.motifRevocation()).contains("Retrait demandé par l'usager");
    }

    @Test
    @DisplayName("ne se révoque pas deux fois")
    void neSeRevoquePasDeuxFois() {
        Consentement consentement = consentement(PorteeConsentement.consultationSeule());
        consentement.revoquer("Motif", OCTROI.plus(Duration.ofDays(1)));

        assertThatThrownBy(() -> consentement.revoquer("Encore", OCTROI.plus(Duration.ofDays(2))))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("déjà révoqué");
    }

    @Test
    @DisplayName("ne se révoque pas avant d'avoir été accordé")
    void neSeRevoquePasAvantLOctroi() {
        Consentement consentement = consentement(PorteeConsentement.consultationSeule());

        assertThatThrownBy(() -> consentement.revoquer("Motif", OCTROI.minus(Duration.ofDays(1))))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("distingue les trois permissions de la portée")
    void distingueLesPermissions() {
        Consentement consultation = consentement(PorteeConsentement.consultationSeule());

        assertThat(consultation.autoriseLaConsultationA(OCTROI)).isTrue();
        assertThat(consultation.autoriseLaSaisieA(OCTROI)).isFalse();
        assertThat(consultation.autoriseLesNotificationsA(OCTROI)).isFalse();

        Consentement complet = consentement(PorteeConsentement.soutienComplet());
        assertThat(complet.autoriseLaSaisieA(OCTROI)).isTrue();
        assertThat(complet.autoriseLesNotificationsA(OCTROI)).isTrue();
    }

    @Test
    @DisplayName("exige un bénéficiaire et un intervenant identifiés")
    void exigeLesIdentites() {
        assertThatThrownBy(() -> Consentement.accorder(USAGER, ETABLISSEMENT,
                new Consentement.Beneficiaire("  ", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                        PorteeConsentement.consultationSeule()), OCTROI, "inf.tremblay"))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("bénéficiaire");

        assertThatThrownBy(() -> Consentement.accorder(USAGER, ETABLISSEMENT,
                new Consentement.Beneficiaire("proche.roy", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                        PorteeConsentement.consultationSeule()), OCTROI, ""))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("recueilli");
    }

    @Test
    @DisplayName("le consentement garde la valeur du référentiel désignant le type de son bénéficiaire")
    void leTypeEstUneValeurDuReferentiel() {
        assertThat(consentement(PorteeConsentement.consultationSeule()).typeBeneficiaire())
                .isEqualTo(TypesDeBeneficiaireDEssai.PROCHE_AIDANT);
        assertThatThrownBy(() -> Consentement.accorder(USAGER, ETABLISSEMENT,
                new Consentement.Beneficiaire("proche.roy", null, PorteeConsentement.consultationSeule()),
                OCTROI, "inf.tremblay"))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("type de bénéficiaire");
    }

    @Test
    @DisplayName("le titre de correspondant se lit sur l'attribut du type, jamais sur son code")
    void leTitreSeLitSurLAttribut() {
        assertThat(RoleCorrespondant.duTypeDeBeneficiaire(TypesDeBeneficiaireDEssai.VALEUR_PROCHE_AIDANT))
                .isEqualTo(RoleCorrespondant.PROCHE_AIDANT);
        assertThat(RoleCorrespondant.duTypeDeBeneficiaire(TypesDeBeneficiaireDEssai.VALEUR_PERSONNEL_MILIEU_VIE))
                .isEqualTo(RoleCorrespondant.MILIEU_DE_VIE);
        assertThat(RoleCorrespondant.duTypeDeBeneficiaire(TypesDeBeneficiaireDEssai.nouveau("PROCHE_AIDANT",
                Map.of(Consentement.TITRE_DU_CORRESPONDANT, Consentement.TITRE_MILIEU_DE_VIE))))
                .as("un code d'apparence « proche » déclaré milieu de vie est titré milieu de vie")
                .isEqualTo(RoleCorrespondant.MILIEU_DE_VIE);
        assertThat(RoleCorrespondant.duTypeDeBeneficiaire(TypesDeBeneficiaireDEssai.nouveau("RTF",
                Map.of(Consentement.TITRE_DU_CORRESPONDANT, Consentement.TITRE_MILIEU_DE_VIE))))
                .as("une catégorie créée par l'établissement est titrée comme il l'a déclarée")
                .isEqualTo(RoleCorrespondant.MILIEU_DE_VIE);
        assertThat(RoleCorrespondant.duTypeDeBeneficiaire(TypesDeBeneficiaireDEssai.nouveau("MANDATAIRE",
                Map.of())))
                .as("sans déclaration, un tiers est de l'entourage, non d'une institution")
                .isEqualTo(RoleCorrespondant.PROCHE_AIDANT);
    }
}
