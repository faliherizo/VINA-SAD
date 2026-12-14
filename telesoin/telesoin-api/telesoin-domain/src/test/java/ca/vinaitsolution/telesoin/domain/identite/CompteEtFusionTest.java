package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Critère 19.7, US-647 (ADR-0244) — les comptes d'usager à la fusion : répartition, suspension, avis. */
@DisplayName("Compte de l'usager et fusion de dossiers (US-647)")
class CompteEtFusionTest {

    private static final Instant LE = Instant.parse("2026-12-12T15:00:00Z");
    private static final Instant PLUS_TARD = LE.plusSeconds(3600);
    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final UUID CAUSE = new UUID(0, 47);
    private static final String CONSERVE = new UUID(0, 1).toString();
    private static final String VERSE = new UUID(0, 2).toString();
    private static final String VERSE_AVANT = new UUID(0, 3).toString();

    private static CompteUtilisateur compte(String identifiant, String dossier, boolean actif, Role role) {
        return CompteUtilisateur.reconstituer(identifiant, dossier, ICI, "Rita Tremblay", Set.of(role), LE,
                new CompteUtilisateur.EtatPersiste("empreinte", actif, 0, null, null, false));
    }

    private static CompteUtilisateur usager(String identifiant, String dossier) {
        return compte(identifiant, dossier, true, Role.ROLE_TS_USAGER);
    }

    private static final ComptesAuxDossiersFusionnes.Cotes COTES = new ComptesAuxDossiersFusionnes.Cotes(
            Set.of(CONSERVE), Set.of(VERSE, VERSE_AVANT));

    @Nested
    @DisplayName("Répartition des comptes")
    class Repartition {

        @Test
        @DisplayName("le côté conservé sans compte : ceux du côté versé, dossiers déjà versés compris, sont redirigés")
        void redirection() {
            ComptesAuxDossiersFusionnes repartis = ComptesAuxDossiersFusionnes.repartir(COTES,
                    List.of(usager("aaaa-verse", VERSE), usager("bbbb-avant", VERSE_AVANT)));

            assertThat(repartis.rediriges()).extracting(CompteUtilisateur::identifiant)
                    .containsExactly("aaaa-verse", "bbbb-avant");
            assertThat(repartis.aSuspendre()).isEmpty();
            assertThat(repartis.conserves()).isEmpty();
        }

        @Test
        @DisplayName("les deux côtés ont un compte : celui du versé est à suspendre, celui du conservé est avisé")
        void suspension() {
            ComptesAuxDossiersFusionnes repartis = ComptesAuxDossiersFusionnes.repartir(COTES,
                    List.of(usager("aaaa-verse", VERSE), usager("cccc-garde", CONSERVE)));

            assertThat(repartis.aSuspendre()).extracting(CompteUtilisateur::identifiant).containsExactly("aaaa-verse");
            assertThat(repartis.conserves()).extracting(CompteUtilisateur::identifiant).containsExactly("cccc-garde");
            assertThat(repartis.rediriges()).isEmpty();
        }

        @Test
        @DisplayName("le conservé seul a un compte : rien à suspendre, personne à aviser")
        void conserveSeul() {
            ComptesAuxDossiersFusionnes repartis = ComptesAuxDossiersFusionnes.repartir(COTES,
                    List.of(usager("cccc-garde", CONSERVE)));

            assertThat(repartis.aSuspendre()).isEmpty();
            assertThat(repartis.rediriges()).isEmpty();
            assertThat(repartis.conserves()).isEmpty();
        }

        @Test
        @DisplayName("seuls comptent les comptes d'usager actifs : désactivé, proche ou autre dossier sont ignorés")
        void seulsLesComptesDUsagerActifs() {
            ComptesAuxDossiersFusionnes repartis = ComptesAuxDossiersFusionnes.repartir(COTES, List.of(
                    compte("dddd-inactif", CONSERVE, false, Role.ROLE_TS_USAGER),
                    compte("eeee-proche", CONSERVE, true, Role.ROLE_TS_PROCHE),
                    usager("ffff-ailleurs", new UUID(0, 9).toString()),
                    usager("aaaa-verse", VERSE)));

            assertThat(repartis.rediriges()).extracting(CompteUtilisateur::identifiant).containsExactly("aaaa-verse");
            assertThat(repartis.aSuspendre()).isEmpty();
        }

        @Test
        @DisplayName("les côtés et les listes sont des copies : les modifier après coup ne change rien")
        void copies() {
            java.util.Set<String> verse = new java.util.HashSet<>(Set.of(VERSE));
            ComptesAuxDossiersFusionnes.Cotes cotes = new ComptesAuxDossiersFusionnes.Cotes(Set.of(CONSERVE), verse);
            verse.add(CONSERVE);

            assertThat(cotes.verse()).containsExactly(VERSE);
            assertThatThrownBy(() -> ComptesAuxDossiersFusionnes.repartir(cotes, List.of()).aSuspendre().add(null))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("Suspension")
    class Suspension {

        private final CompteUtilisateur compte = usager("aaaa-verse", VERSE);

        @Test
        @DisplayName("commence en vigueur, pour un motif typé et sa cause, dans l'établissement du compte")
        void commence() {
            SuspensionDeCompte suspension = SuspensionDeCompte.commencer(new UUID(0, 5), compte,
                    MotifDeSuspension.FUSION_DE_DOSSIERS, CAUSE, LE);

            assertThat(suspension.estEnVigueur()).isTrue();
            assertThat(suspension.compte()).isEqualTo("aaaa-verse");
            assertThat(suspension.etablissement()).isEqualTo(ICI);
            assertThat(suspension.motif()).isEqualTo(MotifDeSuspension.FUSION_DE_DOSSIERS);
            assertThat(suspension.cause()).isEqualTo(CAUSE);
            assertThat(suspension.leveeLe()).isEmpty();
        }

        @Test
        @DisplayName("se lève une fois : la lever de nouveau garde le premier instant")
        void seLeveUneFois() {
            SuspensionDeCompte levee = SuspensionDeCompte.commencer(new UUID(0, 5), compte,
                    MotifDeSuspension.FUSION_DE_DOSSIERS, CAUSE, LE).lever(PLUS_TARD);

            assertThat(levee.estEnVigueur()).isFalse();
            assertThat(levee.leveeLe()).contains(PLUS_TARD);
            assertThat(levee.lever(PLUS_TARD.plusSeconds(60))).isSameAs(levee);
        }

        @Test
        @DisplayName("une levée absente vaut « en vigueur »")
        void leveeNulle() {
            assertThat(new SuspensionDeCompte(new UUID(0, 5), ICI, "aaaa-verse", MotifDeSuspension.FUSION_DE_DOSSIERS,
                    CAUSE, LE, null).estEnVigueur()).isTrue();
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({"sans identifiant", "sans établissement", "sans compte", "compte blanc", "sans motif",
            "sans cause", "sans instant"})
        @DisplayName("nomme son compte, son motif, sa cause et sa date, sous une clé traduite")
        void incomplete(String cas) {
            assertThatThrownBy(() -> new SuspensionDeCompte(cas.equals("sans identifiant") ? null : new UUID(0, 5),
                    cas.equals("sans établissement") ? null : ICI,
                    cas.equals("sans compte") ? null : cas.equals("compte blanc") ? " " : "aaaa",
                    cas.equals("sans motif") ? null : MotifDeSuspension.FUSION_DE_DOSSIERS,
                    cas.equals("sans cause") ? null : CAUSE, cas.equals("sans instant") ? null : LE, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .satisfies(refus -> assertThat(((RegleMetierViolee) refus).motif().orElseThrow().cle())
                            .isEqualTo("refus.domaine.identite.suspension-nomme-compte-motif-cause"));
        }
    }

    @Nested
    @DisplayName("Avis au compte")
    class Avis {

        @Test
        @DisplayName("émis non lu au compte; lu une fois, il garde son premier instant")
        void luUneFois() {
            AvisAuCompte avis = AvisAuCompte.emettre(new UUID(0, 6), usager("aaaa-verse", VERSE),
                    NatureDAvisAuCompte.DOSSIER_REGROUPE, CAUSE, LE);

            assertThat(avis.estLu()).isFalse();
            assertThat(avis.compte()).isEqualTo("aaaa-verse");
            assertThat(avis.etablissement()).isEqualTo(ICI);
            AvisAuCompte lu = avis.lu(PLUS_TARD);
            assertThat(lu.luLe()).contains(PLUS_TARD);
            assertThat(lu.lu(PLUS_TARD.plusSeconds(60))).isSameAs(lu);
            assertThat(new AvisAuCompte(new UUID(0, 6), ICI, "x", NatureDAvisAuCompte.FUSION_ANNULEE, CAUSE, LE, null)
                    .estLu()).isFalse();
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({"sans identifiant", "sans établissement", "sans compte", "compte blanc", "sans nature",
            "sans cause", "sans instant"})
        @DisplayName("nomme son compte, sa nature, sa cause et sa date, sous une clé traduite")
        void incomplet(String cas) {
            assertThatThrownBy(() -> new AvisAuCompte(cas.equals("sans identifiant") ? null : new UUID(0, 6),
                    cas.equals("sans établissement") ? null : ICI,
                    cas.equals("sans compte") ? null : cas.equals("compte blanc") ? "" : "aaaa",
                    cas.equals("sans nature") ? null : NatureDAvisAuCompte.AUTRE_COMPTE_SUSPENDU,
                    cas.equals("sans cause") ? null : CAUSE, cas.equals("sans instant") ? null : LE, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .satisfies(refus -> assertThat(((RegleMetierViolee) refus).motif().orElseThrow().cle())
                            .isEqualTo("refus.domaine.identite.avis-nomme-compte-nature-cause"));
        }

        @Test
        @DisplayName("l'avis d'un autre compte est introuvable, sous une clé traduite")
        void introuvable() {
            assertThat(new AvisIntrouvable()).isInstanceOf(RessourceIntrouvable.class).hasMessage("Avis introuvable.")
                    .satisfies(refus -> assertThat(refus.motif().orElseThrow().cle())
                            .isEqualTo("refus.domaine.identite.avis-introuvable"));
        }

        @Test
        @DisplayName("les natures d'avis et les effets sur les comptes, dans leur ordre")
        void listes() {
            assertThat(NatureDAvisAuCompte.values()).containsExactly(NatureDAvisAuCompte.DOSSIER_REGROUPE,
                    NatureDAvisAuCompte.AUTRE_COMPTE_SUSPENDU, NatureDAvisAuCompte.FUSION_ANNULEE);
            assertThat(EffetDeLaFusionSurLesComptes.values()).containsExactly(EffetDeLaFusionSurLesComptes.AUCUN,
                    EffetDeLaFusionSurLesComptes.REDIRIGE, EffetDeLaFusionSurLesComptes.SUSPENDU,
                    EffetDeLaFusionSurLesComptes.RETABLI);
            assertThat(MotifDeSuspension.values()).containsExactly(MotifDeSuspension.FUSION_DE_DOSSIERS,
                    MotifDeSuspension.FIN_DU_SUIVI, MotifDeSuspension.DECES, MotifDeSuspension.INAPTITUDE);
        }
    }
}
