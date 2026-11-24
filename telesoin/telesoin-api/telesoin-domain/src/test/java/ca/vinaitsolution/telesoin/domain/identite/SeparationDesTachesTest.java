package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions.Paire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Séparation des tâches : incompatibilités de permissions et matrice des rôles (critère 18.8, ADR-0082)")
class SeparationDesTachesTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final String PROPOSER = "conservation.epurations.proposer";
    private static final String APPROUVER = "conservation.epurations.approuver";
    private static final String CONSULTER = "conservation.calendrier.consulter";
    private static final SignatureDeVersion SIGNATURE = new SignatureDeVersion("admin.gim",
            Instant.parse("2026-11-24T15:00:00Z"));

    private static final CatalogueDesPermissions CATALOGUE = CatalogueDesPermissions.depuis(CatalogueDesModules.constituer(
            List.of(DescripteurDeModule.declarer("conservation", "1", Set.of(), Set.of("conservation"), true)
                    .avecPermissions("epurations.proposer", "epurations.approuver", "calendrier.consulter"))));

    private static IncompatibiliteDePermissions regle(String une, String autre) {
        return new IncompatibiliteDePermissions(UUID.randomUUID(), GIM, une, autre, "Qui propose n'approuve pas",
                SIGNATURE);
    }

    private static RoleDEtablissement role(String code, boolean actif, String... permissions) {
        return new RoleDEtablissement(new IdentifiantRole(UUID.randomUUID()), GIM, code, "Rôle " + code,
                new java.util.TreeSet<>(Set.of(permissions)), actif, null, true);
    }

    @Nested
    @DisplayName("une incompatibilité")
    class Une {

        @Test
        @DisplayName("range sa paire dans l'ordre alphabétique et nettoie son motif")
        void paireRangee() {
            IncompatibiliteDePermissions regle = new IncompatibiliteDePermissions(UUID.randomUUID(), GIM, PROPOSER,
                    APPROUVER, "  Deux personnes  ", SIGNATURE);

            assertThat(regle.premiere()).isEqualTo(APPROUVER);
            assertThat(regle.seconde()).isEqualTo(PROPOSER);
            assertThat(regle.motif()).isEqualTo("Deux personnes");
            assertThat(regle.memePaireQue(regle(APPROUVER, PROPOSER))).isTrue();
            assertThat(regle.memePaireQue(regle(APPROUVER, CONSULTER))).isFalse();
            assertThat(regle.memePaireQue(regle(CONSULTER, PROPOSER))).isFalse();
            assertThat(regle.memePaireQue(regle(APPROUVER, "conservation.zeta.lire"))).as("même première, autre seconde")
                    .isFalse();
            assertThat(regle.concerne(PROPOSER)).isTrue();
            assertThat(regle.concerne(APPROUVER)).isTrue();
            assertThat(regle.concerne(CONSULTER)).isFalse();
            assertThat(regle.autreQue(PROPOSER)).isEqualTo(APPROUVER);
            assertThat(regle.autreQue(APPROUVER)).isEqualTo(PROPOSER);
            assertThat(regle.estReuniePar(Set.of(PROPOSER, APPROUVER))).isTrue();
            assertThat(regle.estReuniePar(Set.of(PROPOSER))).isFalse();
            assertThat(regle.estReuniePar(Set.of(APPROUVER))).isFalse();
        }

        @Test
        @DisplayName("exige identifiant, établissement, signature, deux permissions différentes et un motif borné")
        void invariantes() {
            UUID id = UUID.randomUUID();
            assertThatThrownBy(() -> new IncompatibiliteDePermissions(null, GIM, PROPOSER, APPROUVER, "m", SIGNATURE))
                    .isInstanceOf(RoleInvalide.class).hasMessageContaining("identifiant");
            assertThatThrownBy(() -> new IncompatibiliteDePermissions(id, null, PROPOSER, APPROUVER, "m", SIGNATURE))
                    .isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new IncompatibiliteDePermissions(id, GIM, PROPOSER, APPROUVER, "m", null))
                    .isInstanceOf(RoleInvalide.class);
            assertThatThrownBy(() -> new IncompatibiliteDePermissions(id, GIM, null, APPROUVER, "m", SIGNATURE))
                    .hasMessageContaining("deux permissions");
            assertThatThrownBy(() -> new IncompatibiliteDePermissions(id, GIM, " ", APPROUVER, "m", SIGNATURE))
                    .hasMessageContaining("deux permissions");
            assertThatThrownBy(() -> new IncompatibiliteDePermissions(id, GIM, PROPOSER, null, "m", SIGNATURE))
                    .hasMessageContaining("deux permissions");
            assertThatThrownBy(() -> new IncompatibiliteDePermissions(id, GIM, PROPOSER, "", "m", SIGNATURE))
                    .hasMessageContaining("deux permissions");
            assertThatThrownBy(() -> new IncompatibiliteDePermissions(id, GIM, PROPOSER, PROPOSER, "m", SIGNATURE))
                    .hasMessageContaining("elle-même");
            assertThatThrownBy(() -> new IncompatibiliteDePermissions(id, GIM, PROPOSER, APPROUVER, null, SIGNATURE))
                    .hasMessageContaining("motif");
            assertThatThrownBy(() -> new IncompatibiliteDePermissions(id, GIM, PROPOSER, APPROUVER, "  ", SIGNATURE))
                    .hasMessageContaining("motif");
            assertThatThrownBy(() -> new IncompatibiliteDePermissions(id, GIM, PROPOSER, APPROUVER, "m".repeat(501),
                    SIGNATURE)).hasMessageContaining("1 à 500");
            assertThat(new IncompatibiliteDePermissions(id, GIM, PROPOSER, APPROUVER, "m".repeat(500), SIGNATURE)
                    .motif()).hasSize(500);
        }

        @Test
        @DisplayName("se déclare sur deux permissions composables, et seulement sur elles")
        void declarer() {
            UUID id = UUID.randomUUID();
            IncompatibiliteDePermissions declaree = IncompatibiliteDePermissions.declarer(id, GIM,
                    new Paire(PROPOSER, APPROUVER, "Qui propose n'approuve pas"), SIGNATURE, CATALOGUE);

            assertThat(declaree.identifiant()).isEqualTo(id);
            assertThat(declaree.premiere()).isEqualTo(APPROUVER);
            assertThat(declaree.declaration()).isEqualTo(SIGNATURE);
            assertThatThrownBy(() -> IncompatibiliteDePermissions.declarer(id, GIM,
                    new Paire(PROPOSER, "plateforme.etablissements.gerer", "m"), SIGNATURE, CATALOGUE))
                    .isInstanceOf(RoleInvalide.class).hasMessageContaining("plateforme.etablissements.gerer");
        }
    }

    @Nested
    @DisplayName("les règles d'un établissement")
    class Regles {

        @Test
        @DisplayName("sans règle, tout se compose : la base livrée reste valide")
        void sansRegle() {
            SeparationDesTaches aucune = SeparationDesTaches.de(null);

            assertThat(aucune.regles()).isEmpty();
            aucune.exigerRoleCompatible(role("TOUT", true, PROPOSER, APPROUVER));
            aucune.exigerCumulCompatible("inf", Set.of(PROPOSER, APPROUVER));
            assertThat(aucune.incompatiblesAvec(PROPOSER)).isEmpty();
        }

        @Test
        @DisplayName("un rôle qui réunit une paire séparée est refusé, et le refus nomme les deux permissions")
        void roleRefuse() {
            SeparationDesTaches separation = SeparationDesTaches.de(List.of(regle(PROPOSER, APPROUVER)));

            separation.exigerRoleCompatible(role("PROPOSE", true, PROPOSER, CONSULTER));
            assertThatThrownBy(() -> separation.exigerRoleCompatible(role("TOUT", true, PROPOSER, APPROUVER)))
                    .isInstanceOf(PermissionsIncompatibles.class)
                    .hasMessageContaining("« " + APPROUVER + " » et « " + PROPOSER + " »")
                    .hasMessageContaining("le rôle « Rôle TOUT »")
                    .hasMessageContaining("Qui propose n'approuve pas")
                    .satisfies(refus -> assertThat(((PermissionsIncompatibles) refus).regle().seconde())
                            .isEqualTo(PROPOSER));
        }

        @Test
        @DisplayName("un cumul qui réunit une paire séparée est refusé au nom du compte")
        void cumulRefuse() {
            SeparationDesTaches separation = SeparationDesTaches.de(List.of(regle(PROPOSER, APPROUVER)));

            separation.exigerCumulCompatible("inf.liaison", Set.of(CONSULTER, APPROUVER));
            assertThatThrownBy(() -> separation.exigerCumulCompatible("inf.liaison", Set.of(PROPOSER, APPROUVER)))
                    .isInstanceOf(PermissionsIncompatibles.class).hasMessageContaining("le compte « inf.liaison »");
        }

        @Test
        @DisplayName("se déclarent une fois par paire, et jamais sur une paire qu'un rôle réunit déjà")
        void declarer() {
            RolesDEtablissement roles = RolesDEtablissement.de(GIM, List.of(role("PROPOSE", true, PROPOSER),
                    role("TOUT", false, CONSULTER, APPROUVER)));
            SeparationDesTaches une = SeparationDesTaches.de(List.of()).declarer(regle(PROPOSER, APPROUVER), roles);

            assertThat(une.regles()).hasSize(1);
            assertThatThrownBy(() -> une.declarer(regle(APPROUVER, PROPOSER), roles))
                    .isInstanceOf(RoleInvalide.class).hasMessageContaining("déjà déclarées incompatibles");
            assertThatThrownBy(() -> une.declarer(regle(CONSULTER, APPROUVER), roles))
                    .as("même désactivé, le rôle réunit la paire").hasMessageContaining("Le rôle « Rôle TOUT »");
            SeparationDesTaches deux = une.declarer(regle(CONSULTER, PROPOSER), roles);
            assertThat(deux.regles()).extracting(IncompatibiliteDePermissions::premiere)
                    .as("rangées par paire").containsExactly(CONSULTER, APPROUVER);
            assertThat(deux.incompatiblesAvec(PROPOSER)).containsExactly(CONSULTER, APPROUVER);
            assertThat(deux.incompatiblesAvec(APPROUVER)).containsExactly(PROPOSER);
        }

        @Test
        @DisplayName("se retrouvent par identifiant; une règle inconnue est introuvable")
        void retrouver() {
            IncompatibiliteDePermissions regle = regle(PROPOSER, APPROUVER);
            SeparationDesTaches separation = SeparationDesTaches.de(List.of(regle(CONSULTER, PROPOSER), regle));

            assertThat(separation.regle(regle.identifiant())).isSameAs(regle);
            assertThatThrownBy(() -> separation.regle(new UUID(0, 1))).isInstanceOf(RessourceIntrouvable.class)
                    .hasMessageContaining("00000000-0000-0000-0000-000000000001");
        }
    }

    @Test
    @DisplayName("le cumul d'une personne compte ses rôles de départ et attribués, désactivés compris")
    void cumul() {
        RoleDEtablissement depart = new RoleDEtablissement(new IdentifiantRole(UUID.randomUUID()), GIM, "INTERVENANT",
                "Intervenant", new java.util.TreeSet<>(Set.of(CONSULTER)), true, Role.ROLE_TS_INTERVENANT, true);
        RoleDEtablissement desactive = role("APPROUVE", false, APPROUVER);
        RoleDEtablissement autre = role("PROPOSE", true, PROPOSER);
        RolesDEtablissement roles = RolesDEtablissement.de(GIM, List.of(depart, desactive, autre));

        assertThat(roles.permissionsCumulees(EnumSet.of(Role.ROLE_TS_INTERVENANT), Set.of(desactive.id())))
                .containsExactly(CONSULTER, APPROUVER);
        assertThat(roles.permissionsCumulees(Set.of(), Set.of())).isEmpty();
    }

    @Test
    @DisplayName("la matrice : une ligne par permission, une colonne par rôle, et les incompatibilités")
    void matrice() {
        RoleDEtablissement depart = new RoleDEtablissement(new IdentifiantRole(UUID.randomUUID()), GIM, "ADMINISTRATION",
                "Administration", new java.util.TreeSet<>(Set.of(APPROUVER, "hors.catalogue")), true,
                Role.ROLE_TS_ADMINISTRATION, true);
        RoleDEtablissement propose = role("PROPOSE", false, PROPOSER);
        MatriceDesRoles matrice = MatriceDesRoles.de(RolesDEtablissement.de(GIM, List.of(propose, depart)),
                CATALOGUE.composables(), SeparationDesTaches.de(List.of(regle(PROPOSER, APPROUVER))));

        assertThat(matrice.entete()).containsExactly("Module", "Permission",
                "ADMINISTRATION — Administration (de départ)", "PROPOSE — Rôle PROPOSE (personnalisé, désactivé)",
                "Incompatible avec");
        assertThat(matrice.lignes()).containsExactly(
                List.of("conservation", CONSULTER, "", "", ""),
                List.of("conservation", APPROUVER, "X", "", PROPOSER),
                List.of("conservation", PROPOSER, "", "X", APPROUVER),
                List.of("hors", "hors.catalogue", "X", "", ""));
        MatriceDesRoles sansPoint = MatriceDesRoles.de(RolesDEtablissement.de(GIM, List.of()), Set.of("orpheline"),
                SeparationDesTaches.de(List.of()));
        assertThat(sansPoint.lignes()).containsExactly(List.of("orpheline", "orpheline", ""));
        assertThat(MatriceDesRoles.de(RolesDEtablissement.de(GIM, List.of(role("ACTIF", true, CONSULTER))), Set.of(),
                SeparationDesTaches.de(List.of())).entete()).contains("ACTIF — Rôle ACTIF (personnalisé)");
    }
}
