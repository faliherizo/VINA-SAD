package ca.vinaitsolution.telesoin.application.donnees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.FinsDeContratEnMemoire;
import ca.vinaitsolution.telesoin.domain.donnees.AccuseDeReceptionRefuse;
import ca.vinaitsolution.telesoin.domain.donnees.ContenuDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.DepotPaquetsDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import ca.vinaitsolution.telesoin.domain.donnees.FinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.FormeDeLArchive;
import ca.vinaitsolution.telesoin.domain.donnees.PaquetDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.ProducteurDePaquet;
import ca.vinaitsolution.telesoin.domain.donnees.SituationDeLExtraction;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * FONC-S05 — l'exploitation produit le paquet de l'établissement en clôture, en consigne la remise;
 * l'organisme en accuse réception, sans session, sur l'empreinte de l'archive.
 */
@DisplayName("Extraction de fin de contrat (FONC-S05)")
class FinDeContratApplicationTest {

    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"),
            ZoneId.of("America/Toronto"));
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final Empreinte EMPREINTE = new Empreinte("d".repeat(64));
    private static final ContexteAutorisation EXPLOITANT = new ContexteAutorisation("exploitation",
            new IdentifiantEtablissement("PLATEFORME"), Set.of(), Set.of(Role.ROLE_TS_SUPER_ADMIN));
    private static final ContexteAutorisation ADMINISTRATION = new ContexteAutorisation("admin.cn", CAPITALE,
            Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION));

    /** L'heure de la Capitale-Nationale, que fixe chaque essai (DYN-05). */
    private Clock horlogeDeLaCapitale = HORLOGE;
    private final AtomicInteger compteur = new AtomicInteger();
    private final Horodatage horodatage = new Horodatage(HORLOGE,
            () -> UUID.fromString("00000000-0000-4000-8000-%012d".formatted(compteur.incrementAndGet())),
            this::horlogeDe);
    private final FinsDeContratEnMemoire finsDeContrat = new FinsDeContratEnMemoire();
    private final Paquets paquets = new Paquets();
    private final Producteur producteur = new Producteur();
    private final DoublesDuDestinataire.ClesEnMemoire cles = new DoublesDuDestinataire.ClesEnMemoire();
    private final DoublesDuDestinataire.ChiffreurDEssai chiffreur = new DoublesDuDestinataire.ChiffreurDEssai();
    private final ConduireLaFinDeContrat conduire =
            new ConduireLaFinDeContrat(new ProductionPourLeDestinataire(producteur, cles, chiffreur), paquets,
                    finsDeContrat, horodatage);
    private final AccuserReceptionDeFinDeContrat accuser = new AccuserReceptionDeFinDeContrat(finsDeContrat, horodatage);

    @BeforeEach
    void engager() {
        finsDeContrat.enregistrer(FinDeContrat.engager(CAPITALE, "exploitation", Optional.empty(), HORLOGE));
    }

    private Clock horlogeDe(IdentifiantEtablissement etablissement) {
        return etablissement.equals(CAPITALE) ? horlogeDeLaCapitale : HORLOGE;
    }

    private VuePaquet produire() {
        conduire.verifierLaProduction(EXPLOITANT, "SQ-CN");
        return conduire.produire(EXPLOITANT, "SQ-CN", FormeDeLArchive.enClair(), new ByteArrayOutputStream());
    }

    private static AccuserReceptionDeFinDeContrat.Accuse demandeDAccuse(String empreinte) {
        return new AccuserReceptionDeFinDeContrat.Accuse("sq-cn", empreinte, "Marie Tremblay", "Archiviste");
    }

    @Nested
    @DisplayName("Conduite par l'exploitation")
    class Conduite {

        @Test
        @DisplayName("la fin de contrat rend l'échéance, les jours restants et le délai contractuel")
        void consulter() {
            VueFinDeContrat vue = conduire.consulter(EXPLOITANT, "SQ-CN");

            assertThat(vue.code()).isEqualTo("SQ-CN");
            assertThat(vue.engageePar()).isEqualTo("exploitation");
            assertThat(vue.engageeA()).isEqualTo(HORLOGE.instant());
            assertThat(vue.expiration()).isEqualTo(LocalDate.of(2026, 11, 17));
            assertThat(vue.echeance()).isEqualTo(LocalDate.of(2026, 12, 17));
            assertThat(vue.delaiEnJours()).isEqualTo(30);
            assertThat(vue.joursRestants()).isEqualTo(30);
            assertThat(vue.situation()).isEqualTo(SituationDeLExtraction.EN_COURS);
            assertThat(vue.remise()).isNull();
            assertThat(vue.accuse()).isNull();
            assertThat(vue.paquets()).isEmpty();
        }

        @Test
        @DisplayName("DYN-05 : l'échéance tombe au jour civil de l'établissement, non à celui de la plateforme")
        void echeanceAuCalendrierDeLEtablissement() {
            // 2026-12-18 05:00 UTC : minuit le 18 à Toronto, encore le 17 (21 h) à Vancouver — jour de l'échéance.
            Instant soirDeLEcheance = Instant.parse("2026-12-18T05:00:00Z");

            horlogeDeLaCapitale = Clock.fixed(soirDeLEcheance, ZoneId.of("America/Toronto"));
            assertThat(conduire.consulter(EXPLOITANT, "SQ-CN").situation()).isEqualTo(SituationDeLExtraction.ECHEANCE_DEPASSEE);

            horlogeDeLaCapitale = Clock.fixed(soirDeLEcheance, ZoneId.of("America/Vancouver"));
            VueFinDeContrat aVancouver = conduire.consulter(EXPLOITANT, "SQ-CN");
            assertThat(aVancouver.situation()).isEqualTo(SituationDeLExtraction.EN_COURS);
            assertThat(aVancouver.joursRestants()).isZero();
        }

        @Test
        @DisplayName("produit le paquet de l'établissement en clôture, au nom de l'exploitant, et en garde la preuve")
        void produit() {
            ByteArrayOutputStream destination = new ByteArrayOutputStream();

            VuePaquet paquet = conduire.produire(EXPLOITANT, "SQ-CN", FormeDeLArchive.enClair(), destination);

            assertThat(destination.toString(StandardCharsets.UTF_8)).isEqualTo("paquet de SQ-CN");
            assertThat(producteur.entetes).singleElement().satisfies(entete -> {
                assertThat(entete.etablissement()).isEqualTo(CAPITALE);
                assertThat(entete.produitPar()).isEqualTo("exploitation");
            });
            assertThat(paquet.empreinte()).isEqualTo(EMPREINTE.valeur());
            assertThat(paquet.demande()).isNull();
            assertThat(conduire.consulter(EXPLOITANT, "SQ-CN").paquets()).containsExactly(paquet);
        }

        @Test
        @DisplayName("ne montre à la remise que les paquets produits depuis l'engagement")
        void paquetsDepuisLEngagement() {
            paquets.enregistrer(paquet(UUID.randomUUID(), HORLOGE.instant().minusSeconds(3600)));

            VuePaquet depuis = produire();

            assertThat(conduire.consulter(EXPLOITANT, "SQ-CN").paquets()).containsExactly(depuis);
        }

        @Test
        @DisplayName("consigne la remise d'un paquet produit, avec son empreinte, son moyen et son auteur")
        void remet() {
            VuePaquet paquet = produire();

            VueFinDeContrat vue = conduire.remettre(EXPLOITANT, "SQ-CN",
                    new ConduireLaFinDeContrat.RemiseDemandee(paquet.identifiant(), "Dépôt sécurisé du MSSS"));

            assertThat(vue.remise()).isEqualTo(new VueFinDeContrat.VueRemise(paquet.identifiant(),
                    EMPREINTE.valeur(), HORLOGE.instant(), "exploitation", "Dépôt sécurisé du MSSS"));
            assertThat(vue.situation()).isEqualTo(SituationDeLExtraction.REMISE_DANS_LE_DELAI);
            assertThat(conduire.consulter(EXPLOITANT, "SQ-CN").remise()).isEqualTo(vue.remise());
        }

        @Test
        @DisplayName("après la remise, aucun nouveau paquet de fin de contrat ni seconde remise")
        void apresLaRemise() {
            VuePaquet paquet = produire();
            conduire.remettre(EXPLOITANT, "SQ-CN", new ConduireLaFinDeContrat.RemiseDemandee(paquet.identifiant(), "Clé"));

            assertThatThrownBy(() -> conduire.verifierLaProduction(EXPLOITANT, "SQ-CN"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà remis");
            assertThatThrownBy(() -> conduire.produire(EXPLOITANT, "SQ-CN",
                    FormeDeLArchive.enClair(), new ByteArrayOutputStream()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(producteur.entetes).hasSize(1);
            assertThatThrownBy(() -> conduire.remettre(EXPLOITANT, "SQ-CN",
                    new ConduireLaFinDeContrat.RemiseDemandee(paquet.identifiant(), "Clé")))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("ADR-0083 : le paquet de fin de contrat est chiffré pour la clé du destinataire de l'établissement")
        void chiffrePourLeDestinataire() {
            cles.enregistrer(new CleEnregistree(IdentifiantEtablissement.capitaleNationale(),
                    DoublesDuDestinataire.cle(DoublesDuDestinataire.EMPREINTE_A), "admin", Instant.EPOCH));
            ByteArrayOutputStream destination = new ByteArrayOutputStream();

            FormeDeLArchive forme = conduire.verifierLaProduction(EXPLOITANT, "SQ-CN");
            VuePaquet paquet = conduire.produire(EXPLOITANT, "SQ-CN", forme, destination);

            assertThat(forme.destinataireEventuel()).contains(DoublesDuDestinataire.EMPREINTE_A);
            assertThat(DoublesDuDestinataire.texte(destination)).isEqualTo("PGP[paquet de SQ-CN]");
            assertThat(paquet.chiffrement().cleDuDestinataire()).isEqualTo("A".repeat(40));
        }

        @Test
        @DisplayName("un paquet inconnu de l'établissement ne se remet pas")
        void paquetInconnu() {
            assertThatThrownBy(() -> conduire.remettre(EXPLOITANT, "SQ-CN",
                    new ConduireLaFinDeContrat.RemiseDemandee(UUID.randomUUID(), "Clé")))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessageContaining("Paquet introuvable");
        }

        @Test
        @DisplayName("un établissement sans fin de contrat engagée n'a rien à extraire")
        void sansEngagement() {
            assertThatThrownBy(() -> conduire.consulter(EXPLOITANT, "SQ-AT"))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessageContaining("« SQ-AT »");
            assertThatThrownBy(() -> conduire.produire(EXPLOITANT, "SQ-AT",
                    FormeDeLArchive.enClair(), new ByteArrayOutputStream()))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("réservé à l'exploitation : l'administration de l'établissement n'y entre pas")
        void reserveALExploitation() {
            assertThatThrownBy(() -> conduire.consulter(ADMINISTRATION, "SQ-CN")).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> conduire.verifierLaProduction(ADMINISTRATION, "SQ-CN"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> conduire.produire(ADMINISTRATION, "SQ-CN",
                    FormeDeLArchive.enClair(), new ByteArrayOutputStream()))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> conduire.remettre(ADMINISTRATION, "SQ-CN",
                    new ConduireLaFinDeContrat.RemiseDemandee(UUID.randomUUID(), "Clé")))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(producteur.entetes).isEmpty();
        }
    }

    @Nested
    @DisplayName("Accusé de réception de l'organisme")
    class Accuse {

        private void remettre() {
            VuePaquet paquet = produire();
            conduire.remettre(EXPLOITANT, "SQ-CN", new ConduireLaFinDeContrat.RemiseDemandee(paquet.identifiant(), "Clé"));
        }

        @Test
        @DisplayName("s'inscrit sur l'empreinte recalculée, en majuscules ou entourée d'espaces, avec son auteur")
        void accuse() {
            remettre();

            VueFinDeContrat.VueAccuse vue = accuser.accuser(demandeDAccuse("  " + "D".repeat(64) + " "));

            assertThat(vue).isEqualTo(new VueFinDeContrat.VueAccuse("SQ-CN", HORLOGE.instant(), "Marie Tremblay",
                    "Archiviste"));
            assertThat(conduire.consulter(EXPLOITANT, "SQ-CN").accuse()).isEqualTo(vue);
        }

        @Test
        @DisplayName("refusé d'un même message : rien de remis, autre empreinte, établissement inconnu, second accusé")
        void refus() {
            assertThatThrownBy(() -> accuser.accuser(demandeDAccuse(EMPREINTE.valeur())))
                    .isInstanceOf(AccuseDeReceptionRefuse.class);
            remettre();
            assertThatThrownBy(() -> accuser.accuser(demandeDAccuse("e".repeat(64))))
                    .isInstanceOf(AccuseDeReceptionRefuse.class);
            assertThatThrownBy(() -> accuser.accuser(new AccuserReceptionDeFinDeContrat.Accuse("SQ-AT",
                    EMPREINTE.valeur(), "M. T.", "Archiviste"))).isInstanceOf(AccuseDeReceptionRefuse.class);
            accuser.accuser(demandeDAccuse(EMPREINTE.valeur()));
            assertThatThrownBy(() -> accuser.accuser(demandeDAccuse(EMPREINTE.valeur())))
                    .isInstanceOf(AccuseDeReceptionRefuse.class);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {" ", "abc", "zz"})
        @DisplayName("une empreinte absente ou mal formée est refusée du même message")
        void empreinteMalFormee(String saisie) {
            remettre();

            assertThatThrownBy(() -> accuser.accuser(demandeDAccuse(saisie))).isInstanceOf(AccuseDeReceptionRefuse.class);
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = " ")
        @DisplayName("un code d'établissement absent est refusé du même message")
        void codeAbsent(String code) {
            assertThatThrownBy(() -> accuser.accuser(new AccuserReceptionDeFinDeContrat.Accuse(code,
                    EMPREINTE.valeur(), "M. T.", "Archiviste"))).isInstanceOf(AccuseDeReceptionRefuse.class);
        }
    }

    private static PaquetDeDonnees paquet(UUID identifiant, Instant produitA) {
        return new PaquetDeDonnees(new EnTeteDuPaquet(identifiant, CAPITALE, produitA, "admin.cn"),
                new ContenuDuPaquet("049-fin-de-contrat",
                        List.of(new FichierDuPaquet("manifeste.json", 0, 900, EMPREINTE)), EMPREINTE, 2048),
                Optional.empty());
    }

    /** Écrit un contenu reconnaissable et rend un contenu d'empreinte connue. */
    private static final class Producteur implements ProducteurDePaquet {

        private final List<EnTeteDuPaquet> entetes = new ArrayList<>();

        @Override
        public ContenuDuPaquet produire(EnTeteDuPaquet entete, OutputStream destination) {
            entetes.add(entete);
            try {
                destination.write(("paquet de " + entete.etablissement().code()).getBytes(StandardCharsets.UTF_8));
            } catch (java.io.IOException echec) {
                throw new java.io.UncheckedIOException(echec);
            }
            return paquet(entete.identifiant(), entete.produitA()).contenu();
        }
    }

    private static final class Paquets implements DepotPaquetsDeDonnees {

        private final List<PaquetDeDonnees> lignes = new ArrayList<>();

        @Override
        public void enregistrer(PaquetDeDonnees paquet) {
            lignes.add(0, paquet);
        }

        @Override
        public List<PaquetDeDonnees> lister(IdentifiantEtablissement etablissement) {
            return lignes.stream().filter(paquet -> paquet.entete().etablissement().equals(etablissement)).toList();
        }
    }
}
