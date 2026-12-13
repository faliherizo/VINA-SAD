package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Activation d'une invitation au portail (US-643, ADR-0244)")
class ActivationDeLInvitationTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-12T15:00:00Z");
    private static final LocalDate NAISSANCE = LocalDate.of(1948, 5, 31);
    private static final IdentifiantDeConnexionAttribue COMPTE = new IdentifiantDeConnexionAttribue("u7kq-3mpx-9w");

    private static AleaDesInvitations aleaSequentiel() {
        int[] compteur = {0};
        return nombre -> {
            byte[] octets = new byte[nombre];
            for (int rang = 0; rang < nombre; rang++) {
                octets[rang] = (byte) compteur[0]++;
            }
            return octets;
        };
    }

    private static InvitationEmise emettre(OrigineDeLInvitation origine) {
        return InvitationAuPortailDeLUsager.emettre(new InvitationAuPortailDeLUsager.Destination(
                        new IdentifiantUsager(new UUID(0x643, 1)), IdentifiantEtablissement.capitaleNationale(),
                        Optional.empty()),
                new InvitationAuPortailDeLUsager.Emission("inf.julie", MAINTENANT, DureeDeLInvitation.parDefaut()),
                origine, aleaSequentiel());
    }

    private static PreuveDeRemise preuve(CodeDeRemise code, LocalDate naissance) {
        return new PreuveDeRemise(code, naissance);
    }

    @Nested
    @DisplayName("essai d'activation")
    class Essai {

        @Test
        @DisplayName("code juste et date de la fiche : accepté, sans rien compter ni consommer")
        void accepte() {
            InvitationEmise emise = emettre(OrigineDeLInvitation.PERSONNEL);
            InvitationAuPortailDeLUsager invitation = emise.invitation();

            assertThat(invitation.tenterLActivation(preuve(emise.code(), NAISSANCE), NAISSANCE, MAINTENANT)).isTrue();
            assertThat(invitation.activation()).isEqualTo(
                    InvitationAuPortailDeLUsager.Activation.aucune(OrigineDeLInvitation.PERSONNEL));
            assertThat(invitation.etatA(MAINTENANT)).isEqualTo(EtatDeLInvitation.ACTIVE);
        }

        @Test
        @DisplayName("le code se saisit sans casse, espaces ni traits d'union")
        void codeSaisiLibrement() {
            InvitationEmise emise = emettre(OrigineDeLInvitation.PERSONNEL);
            String saisi = " " + emise.code().valeur().substring(0, 4).toLowerCase() + " - "
                    + emise.code().valeur().substring(4) + " ";

            assertThat(emise.invitation().tenterLActivation(preuve(CodeDeRemise.saisi(saisi), NAISSANCE), NAISSANCE,
                    MAINTENANT)).isTrue();
            assertThat(CodeDeRemise.saisi(null).valeur()).isEmpty();
        }

        @Test
        @DisplayName("code faux, date fausse ou fiche absente : refusé et compté")
        void refusesEtComptees() {
            InvitationEmise emise = emettre(OrigineDeLInvitation.PERSONNEL);
            InvitationAuPortailDeLUsager invitation = emise.invitation();

            assertThat(invitation.tenterLActivation(preuve(new CodeDeRemise("AAAAAAAA"), NAISSANCE), NAISSANCE,
                    MAINTENANT)).isFalse();
            assertThat(invitation.tenterLActivation(preuve(emise.code(), NAISSANCE.plusDays(1)), NAISSANCE,
                    MAINTENANT)).isFalse();
            assertThat(invitation.tenterLActivation(preuve(emise.code(), NAISSANCE), null, MAINTENANT)).isFalse();

            assertThat(invitation.activation().echecs()).isEqualTo(3);
            assertThat(invitation.etatA(MAINTENANT)).isEqualTo(EtatDeLInvitation.ACTIVE);
        }

        @Test
        @DisplayName("le cinquième essai faux révoque l'invitation; le bon code ne l'ouvre plus")
        void cinqEssaisFauxRevoquent() {
            InvitationEmise emise = emettre(OrigineDeLInvitation.PERSONNEL);
            InvitationAuPortailDeLUsager invitation = emise.invitation();
            for (int essai = 0; essai < InvitationAuPortailDeLUsager.ECHECS_AVANT_REVOCATION; essai++) {
                invitation.tenterLActivation(preuve(emise.code(), NAISSANCE.minusDays(1)), NAISSANCE, MAINTENANT);
            }

            assertThat(invitation.etatA(MAINTENANT)).isEqualTo(EtatDeLInvitation.REVOQUEE);
            assertThat(invitation.cycle().revoqueeA()).isEqualTo(MAINTENANT);
            assertThat(invitation.cycle().revoqueePar()).isEqualTo(InvitationAuPortailDeLUsager.REVOQUEE_PAR_LES_ECHECS);
            assertThat(invitation.tenterLActivation(preuve(emise.code(), NAISSANCE), NAISSANCE, MAINTENANT)).isFalse();
            assertThat(invitation.activation().echecs()).isEqualTo(5);
        }

        @Test
        @DisplayName("échue, révoquée ou consommée : refusée sans rien compter")
        void invitationClose() {
            InvitationEmise echue = emettre(OrigineDeLInvitation.PERSONNEL);
            Instant apres = MAINTENANT.plus(Duration.ofHours(72));
            assertThat(echue.invitation().tenterLActivation(preuve(echue.code(), NAISSANCE), NAISSANCE, apres))
                    .isFalse();
            assertThat(echue.invitation().activation().echecs()).isZero();

            InvitationEmise revoquee = emettre(OrigineDeLInvitation.PERSONNEL);
            revoquee.invitation().revoquer("inf.julie", MAINTENANT);
            assertThat(revoquee.invitation().tenterLActivation(preuve(revoquee.code(), NAISSANCE), NAISSANCE,
                    MAINTENANT)).isFalse();

            InvitationEmise consommee = emettre(OrigineDeLInvitation.PERSONNEL);
            consommee.invitation().consommer(MAINTENANT, COMPTE, false);
            assertThat(consommee.invitation().tenterLActivation(preuve(consommee.code(), NAISSANCE), NAISSANCE,
                    MAINTENANT)).isFalse();
            assertThat(consommee.invitation().activation().echecs()).isZero();
        }
    }

    @Nested
    @DisplayName("consommation")
    class Consommation {

        @Test
        @DisplayName("consommée, l'invitation retient le compte ouvert et le second facteur imposé")
        void consommee() {
            InvitationAuPortailDeLUsager invitation = emettre(OrigineDeLInvitation.PERSONNEL).invitation();

            invitation.consommer(MAINTENANT, COMPTE, true);

            assertThat(invitation.etatA(MAINTENANT)).isEqualTo(EtatDeLInvitation.CONSOMMEE);
            assertThat(invitation.cycle().consommeeA()).isEqualTo(MAINTENANT);
            assertThat(invitation.activation()).isEqualTo(new InvitationAuPortailDeLUsager.Activation(
                    OrigineDeLInvitation.PERSONNEL, 0, "u7kq-3mpx-9w", true));
            assertThatThrownBy(() -> invitation.consommer(MAINTENANT, COMPTE, false))
                    .isInstanceOf(InvitationNonActive.class);
        }

        @Test
        @DisplayName("une invitation échue ne se consomme pas")
        void echueNeSeConsommePas() {
            InvitationAuPortailDeLUsager invitation = emettre(OrigineDeLInvitation.PERSONNEL).invitation();

            assertThatThrownBy(() -> invitation.consommer(MAINTENANT.plus(Duration.ofDays(4)), COMPTE, false))
                    .isInstanceOf(InvitationNonActive.class);
        }
    }

    @Nested
    @DisplayName("origine et reconstitution")
    class Origine {

        @Test
        @DisplayName("la demande de l'usager impose le second facteur; le geste du personnel, non")
        void origines() {
            assertThat(OrigineDeLInvitation.DEMANDE_DE_L_USAGER.imposeLeSecondFacteur()).isTrue();
            assertThat(OrigineDeLInvitation.PERSONNEL.imposeLeSecondFacteur()).isFalse();
            assertThat(emettre(OrigineDeLInvitation.DEMANDE_DE_L_USAGER).invitation().origine())
                    .isEqualTo(OrigineDeLInvitation.DEMANDE_DE_L_USAGER);
        }

        @Test
        @DisplayName("venue d'une demande (US-650), elle n'exige aucun code : la date de naissance seule, au même coût")
        void demandeSansCode() {
            InvitationEmise emise = emettre(OrigineDeLInvitation.DEMANDE_DE_L_USAGER);
            InvitationAuPortailDeLUsager invitation = emise.invitation();

            assertThat(OrigineDeLInvitation.DEMANDE_DE_L_USAGER.exigeLeCodeDeRemise()).isFalse();
            assertThat(OrigineDeLInvitation.PERSONNEL.exigeLeCodeDeRemise()).isTrue();
            assertThat(invitation.tenterLActivation(preuve(CodeDeRemise.saisi(""), NAISSANCE.plusDays(1)), NAISSANCE,
                    MAINTENANT)).isFalse();
            assertThat(invitation.activation().echecs()).isEqualTo(1);
            assertThat(invitation.tenterLActivation(preuve(CodeDeRemise.saisi(null), NAISSANCE), NAISSANCE,
                    MAINTENANT)).isTrue();
            assertThat(emettre(OrigineDeLInvitation.PERSONNEL).invitation().tenterLActivation(
                    preuve(CodeDeRemise.saisi(""), NAISSANCE), NAISSANCE, MAINTENANT)).isFalse();
        }

        @Test
        @DisplayName("reconstituée, l'invitation garde son origine, ses essais et son compte")
        void reconstitution() {
            InvitationAuPortailDeLUsager emise = emettre(OrigineDeLInvitation.DEMANDE_DE_L_USAGER).invitation();
            InvitationAuPortailDeLUsager.Activation activation = new InvitationAuPortailDeLUsager.Activation(
                    OrigineDeLInvitation.DEMANDE_DE_L_USAGER, 2, null, false);

            InvitationAuPortailDeLUsager relue = InvitationAuPortailDeLUsager.reconstituer(emise.identifiant(),
                    new InvitationAuPortailDeLUsager.Destination(emise.usager(), emise.etablissement(), emise.proche()),
                    emise.secrets(), emise.cycle(), activation);

            assertThat(relue.activation()).isEqualTo(activation);
        }

        @Test
        @DisplayName("les essais faux se comptent de zéro à cinq, et l'origine est obligatoire")
        void bornes() {
            assertThatThrownBy(() -> new InvitationAuPortailDeLUsager.Activation(OrigineDeLInvitation.PERSONNEL, -1,
                    null, false)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InvitationAuPortailDeLUsager.Activation(OrigineDeLInvitation.PERSONNEL, 6,
                    null, false)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new InvitationAuPortailDeLUsager.Activation(null, 0, null, false))
                    .isInstanceOf(NullPointerException.class);
            assertThat(new InvitationAuPortailDeLUsager.Activation(OrigineDeLInvitation.PERSONNEL, 5, null, false)
                    .echecs()).isEqualTo(5);
        }
    }

    @Nested
    @DisplayName("valeurs de l'activation")
    class Valeurs {

        @Test
        @DisplayName("l'identifiant attribué a la forme xxxx-xxxx-xx, tirée sans biais de l'alphabet sans ambiguïté")
        void identifiantAttribue() {
            IdentifiantDeConnexionAttribue tire = IdentifiantDeConnexionAttribue.tirer(nombre -> new byte[] {
                    0, 1, 2, 3, 31, 32, 63, (byte) 0xFF, 8, 9});

            assertThat(tire.valeur()).isEqualTo("abcd-9a99-jk");
            assertThat(IdentifiantDeConnexionAttribue.ALPHABET).hasSize(32).doesNotContain("0", "1", "i", "o");
        }

        @Test
        @DisplayName("un identifiant attribué mal formé est refusé")
        void identifiantMalForme() {
            for (String malForme : new String[] {null, "", "rita.tremblay", "u7kq3mpx9w", "U7KQ-3MPX-9W", "u0kq-3mpx-9w"}) {
                assertThatThrownBy(() -> new IdentifiantDeConnexionAttribue(malForme))
                        .as(String.valueOf(malForme)).isInstanceOf(RegleMetierViolee.class)
                        .satisfies(refus -> assertThat(((RegleMetierViolee) refus).motif().orElseThrow().cle())
                                .isEqualTo("refus.domaine.usager.identifiant-attribue-mal-forme"));
            }
        }

        @Test
        @DisplayName("la preuve exige un code et une date; les refus sont typés et traduisibles")
        void preuveEtRefus() {
            assertThatThrownBy(() -> new PreuveDeRemise(null, NAISSANCE)).isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new PreuveDeRemise(new CodeDeRemise("A"), null))
                    .isInstanceOf(NullPointerException.class);
            assertThat(new ActivationRefusee()).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("date de naissance").hasMessageNotContaining("faux");
            assertThat(new ActivationRefusee().motif()).isPresent();
            assertThat(new AucunIdentifiantLibre().getMessage()).contains("identifiant");
        }
    }
}
