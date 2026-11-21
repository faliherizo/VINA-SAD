package ca.vinaitsolution.telesoin.domain.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.demande.Destinataire;
import ca.vinaitsolution.telesoin.domain.demande.PartenairesDestinataires.PartenaireDestinataire;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.MandatsDesPartenaires.MandatConfie;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Lot I — critères 2.4, 8.2 à 8.6 du Devis (ADR-0047) : le mandat comme titre d'accès du partenaire, les
 * échanges et signalements qui s'y rattachent, les avis du portail, et ce que les demandes et les services rendus
 * en savent par leurs ports.
 */
@DisplayName("Mandats, échanges et avis des partenaires (critères 2.4, 8.2 à 8.6)")
class MandatsEtAvisTest {

    static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ESSAI");
    static final UUID PARTENAIRE = new UUID(4, 1);
    static final UUID ENTENTE = new UUID(5, 1);
    static final UUID ORIENTATION = new UUID(7, 1);
    static final UUID DEMANDE = new UUID(8, 1);
    static final IdentifiantUsager USAGER = new IdentifiantUsager(new UUID(3, 1));
    static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(new UUID(2, 1));
    static final IdentifiantValeur AIDE = new IdentifiantValeur(new UUID(1, 1));
    static final Instant CONFIE = Instant.parse("2027-02-01T14:00:00Z");

    static Mandat mandat() {
        return new Mandat(new UUID(9, 1), ICI, PARTENAIRE, ENTENTE, ORIENTATION, DEMANDE, USAGER, EQUIPE, AIDE,
                "eesad.julie", CONFIE, null);
    }

    @Nested
    @DisplayName("Mandat")
    class Mandats {

        @Test
        @DisplayName("un mandat est en cours de son acceptation à sa fin, qui vient une fois, motivée")
        void cycle() {
            Mandat mandat = mandat();
            Mandat termine = mandat.terminer(new Mandat.Fin("inf.gagnon", CONFIE.plusSeconds(3600), " Service terminé "));

            assertThat(mandat.estEnCours()).isTrue();
            assertThat(mandat.estEnCoursA(CONFIE.minusSeconds(1))).isFalse();
            assertThat(mandat.estEnCoursA(CONFIE)).isTrue();
            assertThat(termine.estEnCours()).isFalse();
            assertThat(termine.estEnCoursA(CONFIE.plusSeconds(10))).isTrue();
            assertThat(termine.estEnCoursA(CONFIE.plusSeconds(3600))).isFalse();
            assertThat(termine.fin().orElseThrow().motif()).isEqualTo("Service terminé");
            mandat.exigerEnCours();
            assertThatThrownBy(termine::exigerEnCours).hasMessageContaining("a pris fin");
            assertThatThrownBy(() -> termine.terminer(new Mandat.Fin("a", CONFIE.plusSeconds(7200), "m")))
                    .hasMessage("Ce mandat a déjà pris fin.");
        }

        @Test
        @DisplayName("un mandat ne prend pas fin avant d'avoir été confié")
        void finAvantLeDebut() {
            assertThatThrownBy(() -> mandat().terminer(new Mandat.Fin("a", CONFIE.minusSeconds(1), "m")))
                    .hasMessage("Un mandat ne prend pas fin avant d'avoir été confié.");
        }

        @Test
        @DisplayName("la fin dit qui, quand, pourquoi")
        void finValide() {
            assertThatThrownBy(() -> new Mandat.Fin(null, CONFIE, "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Mandat.Fin(" ", CONFIE, "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Mandat.Fin("a", null, "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Mandat.Fin("a", CONFIE, " ")).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un mandat nomme chacun de ses éléments")
        void exigences() {
            List<Function<Object[], Object[]>> retraits = List.of(
                    a -> remplacer(a, 2, null), a -> remplacer(a, 3, null), a -> remplacer(a, 4, null),
                    a -> remplacer(a, 5, null), a -> remplacer(a, 6, null), a -> remplacer(a, 7, null),
                    a -> remplacer(a, 8, null));
            for (Function<Object[], Object[]> retrait : retraits) {
                Object[] a = retrait.apply(elements());
                assertThatThrownBy(() -> construire(a)).isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("Un mandat nomme");
            }
            for (Object[] a : List.of(remplacer(elements(), 9, null), remplacer(elements(), 9, " "),
                    remplacer(elements(), 10, null))) {
                assertThatThrownBy(() -> construire(a)).hasMessage("Un mandat dit qui l'a accepté et quand.");
            }
        }

        private static Object[] elements() {
            return new Object[] {new UUID(9, 1), ICI, PARTENAIRE, ENTENTE, ORIENTATION, DEMANDE, USAGER, EQUIPE, AIDE,
                "eesad.julie", CONFIE};
        }

        private static Object[] remplacer(Object[] elements, int rang, Object valeur) {
            Object[] copie = Arrays.copyOf(elements, elements.length);
            copie[rang] = valeur;
            return copie;
        }

        private static Mandat construire(Object[] a) {
            return new Mandat((UUID) a[0], (IdentifiantEtablissement) a[1], (UUID) a[2], (UUID) a[3], (UUID) a[4],
                    (UUID) a[5], (IdentifiantUsager) a[6], (IdentifiantEquipe) a[7], (IdentifiantValeur) a[8],
                    (String) a[9], (Instant) a[10], Optional.empty());
        }
    }

    @Nested
    @DisplayName("Messages et signalements")
    class Echanges {

        @Test
        @DisplayName("un message est imputable, daté, d'un côté, et porte un texte")
        void message() {
            MessageDeMandat message = new MessageDeMandat(new UUID(10, 1), new UUID(9, 1), "eesad.julie",
                    CoteDeLEchange.PARTENAIRE, CONFIE, " Visite faite ");

            assertThat(message.texte()).isEqualTo("Visite faite");
            assertThatThrownBy(() -> new MessageDeMandat(new UUID(10, 1), new UUID(9, 1), null,
                    CoteDeLEchange.PARTENAIRE, CONFIE, "t")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new MessageDeMandat(new UUID(10, 1), new UUID(9, 1), " ",
                    CoteDeLEchange.PARTENAIRE, CONFIE, "t")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new MessageDeMandat(new UUID(10, 1), new UUID(9, 1), "a", null, CONFIE, "t"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new MessageDeMandat(new UUID(10, 1), new UUID(9, 1), "a",
                    CoteDeLEchange.ETABLISSEMENT, null, "t")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new MessageDeMandat(new UUID(10, 1), new UUID(9, 1), "a",
                    CoteDeLEchange.ETABLISSEMENT, CONFIE, " ")).hasMessage("Un message porte un texte.");
        }

        @Test
        @DisplayName("un signalement se prend en charge une fois, en disant la suite donnée")
        void signalement() {
            Signalement signalement = new Signalement(new UUID(11, 1), new UUID(9, 1), AIDE, " Usager absent ",
                    "eesad.julie", CONFIE, null);
            Signalement pris = signalement.prendreEnCharge(new Signalement.PriseEnCharge("inf.gagnon", CONFIE,
                    "Appel à la famille"));

            assertThat(signalement.estPrisEnCharge()).isFalse();
            assertThat(signalement.description()).isEqualTo("Usager absent");
            assertThat(pris.estPrisEnCharge()).isTrue();
            assertThatThrownBy(() -> pris.prendreEnCharge(new Signalement.PriseEnCharge("a", CONFIE, "s")))
                    .hasMessage("Ce signalement est déjà pris en charge.");
        }

        @Test
        @DisplayName("un signalement a une nature, une description, un auteur et une date")
        void signalementValide() {
            assertThatThrownBy(() -> new Signalement(new UUID(11, 1), new UUID(9, 1), null, "d", "a", CONFIE, null))
                    .hasMessage("Un signalement a une nature et une description.");
            assertThatThrownBy(() -> new Signalement(new UUID(11, 1), new UUID(9, 1), AIDE, " ", "a", CONFIE, null))
                    .hasMessage("Un signalement a une nature et une description.");
            assertThatThrownBy(() -> new Signalement(new UUID(11, 1), new UUID(9, 1), AIDE, "d", null, CONFIE, null))
                    .hasMessage("Un signalement est imputable et daté.");
            assertThatThrownBy(() -> new Signalement(new UUID(11, 1), new UUID(9, 1), AIDE, "d", " ", CONFIE, null))
                    .hasMessage("Un signalement est imputable et daté.");
            assertThatThrownBy(() -> new Signalement(new UUID(11, 1), new UUID(9, 1), AIDE, "d", "a", null, null))
                    .hasMessage("Un signalement est imputable et daté.");
            assertThatThrownBy(() -> new Signalement.PriseEnCharge(null, CONFIE, "s")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Signalement.PriseEnCharge(" ", CONFIE, "s")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Signalement.PriseEnCharge("a", null, "s")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Signalement.PriseEnCharge("a", CONFIE, null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Avis du portail")
    class Avis {

        static final Instant MAINTENANT = Instant.parse("2027-03-01T12:00:00Z");

        @Test
        @DisplayName("une demande en attente est un avis, quel que soit son âge, et passe avant le reste")
        void demandeEnAttente() {
            UUID orientation = new UUID(7, 2);
            List<FilDesAvis.Avis> avis = new FilDesAvis(MAINTENANT)
                    .fait(NatureDAvis.DEMANDE_RETIREE, new UUID(7, 3), MAINTENANT.minusSeconds(60))
                    .demandeEnAttente(orientation, MAINTENANT.minus(Duration.ofDays(90))).avis();

            assertThat(avis).extracting(FilDesAvis.Avis::nature)
                    .containsExactly(NatureDAvis.NOUVELLE_DEMANDE, NatureDAvis.DEMANDE_RETIREE);
            assertThat(avis.getFirst().reference()).isEqualTo(orientation);
        }

        @Test
        @DisplayName("un fait passé reste un avis pendant la fenêtre de rappel, ni avant ni après")
        void fenetre() {
            UUID mandat = new UUID(9, 1);
            List<FilDesAvis.Avis> avis = new FilDesAvis(MAINTENANT)
                    .fait(NatureDAvis.MESSAGE_RECU, mandat, MAINTENANT.minus(FilDesAvis.FENETRE))
                    .fait(NatureDAvis.MANDAT_TERMINE, mandat, MAINTENANT.minus(FilDesAvis.FENETRE).minusSeconds(1))
                    .fait(NatureDAvis.SIGNALEMENT_PRIS_EN_CHARGE, mandat, MAINTENANT.plusSeconds(1))
                    .fait(NatureDAvis.SIGNALEMENT_PRIS_EN_CHARGE, mandat, MAINTENANT).avis();

            assertThat(avis).extracting(FilDesAvis.Avis::nature)
                    .containsExactly(NatureDAvis.MESSAGE_RECU, NatureDAvis.SIGNALEMENT_PRIS_EN_CHARGE);
        }

        @Test
        @DisplayName("une échéance avise dès l'horizon d'anticipation, échue comprise")
        void echeances() {
            UUID mandat = new UUID(9, 1);
            List<FilDesAvis.Avis> avis = new FilDesAvis(MAINTENANT)
                    .echeanceDeLaDemande(mandat, MAINTENANT.plus(FilDesAvis.HORIZON_DES_ECHEANCES))
                    .echeanceDeLaDemande(mandat, MAINTENANT.minus(Duration.ofDays(2)))
                    .echeanceDeLaDemande(mandat, MAINTENANT.plus(FilDesAvis.HORIZON_DES_ECHEANCES).plusSeconds(1))
                    .avis();

            assertThat(avis).hasSize(2).allSatisfy(un -> assertThat(un.nature())
                    .isEqualTo(NatureDAvis.ECHEANCE_DE_LA_DEMANDE));
            assertThat(avis.getFirst().le()).isAfter(avis.getLast().le());
        }

        @Test
        @DisplayName("la fin d'une entente avise dans la fenêtre à venir, pas une fois passée")
        void finDEntente() {
            UUID entente = new UUID(5, 1);
            List<FilDesAvis.Avis> avis = new FilDesAvis(MAINTENANT)
                    .finDEntente(entente, MAINTENANT)
                    .finDEntente(entente, MAINTENANT.minusSeconds(1))
                    .finDEntente(entente, MAINTENANT.plus(FilDesAvis.FENETRE).plusSeconds(1))
                    .finDEntente(entente, MAINTENANT.plus(FilDesAvis.FENETRE)).avis();

            assertThat(avis).hasSize(2);
        }

        @Test
        @DisplayName("chaque nature a son libellé et dit si elle attend un geste")
        void natures() {
            assertThat(NatureDAvis.NOUVELLE_DEMANDE.actionRequise()).isTrue();
            assertThat(NatureDAvis.MANDAT_TERMINE.actionRequise()).isFalse();
            assertThat(NatureDAvis.FIN_D_ENTENTE.libelle()).isEqualTo("Fin prochaine d'une entente");
            assertThatThrownBy(() -> new FilDesAvis.Avis(null, MAINTENANT, PARTENAIRE))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new FilDesAvis.Avis(NatureDAvis.MESSAGE_RECU, null, PARTENAIRE))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new FilDesAvis.Avis(NatureDAvis.MESSAGE_RECU, MAINTENANT, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("Ce qu'en savent les autres modules")
    class Ports {

        @Test
        @DisplayName("une orientation vers un partenaire le nomme")
        void destinataire() {
            Destinataire.Partenaire destinataire = new Destinataire.Partenaire(PARTENAIRE);

            assertThat(destinataire.type()).isEqualTo("PARTENAIRE");
            assertThatThrownBy(() -> new Destinataire.Partenaire(null))
                    .hasMessage("Une orientation vers un partenaire le nomme.");
        }

        @Test
        @DisplayName("on n'oriente que vers un partenaire qui en reçoit, pour un service qu'une entente couvre")
        void partenaireDestinataire() {
            new PartenaireDestinataire(PARTENAIRE, "EÉSAD", true, Set.of(AIDE)).exigerPour(AIDE);

            assertThat(new PartenaireDestinataire(PARTENAIRE, "EÉSAD", true, null).servicesCouverts()).isEmpty();
            assertThatThrownBy(() -> new PartenaireDestinataire(PARTENAIRE, "EÉSAD", false, Set.of(AIDE))
                    .exigerPour(AIDE)).hasMessageContaining("« EÉSAD » ne reçoit pas d'orientation");
            assertThatThrownBy(() -> new PartenaireDestinataire(PARTENAIRE, "EÉSAD", true, Set.of())
                    .exigerPour(AIDE)).hasMessageContaining("Aucune entente en vigueur avec « EÉSAD »");
        }

        @Test
        @DisplayName("un mandat couvre les occurrences de sa demande qui débutent pendant qu'il est en cours")
        void mandatConfie() {
            MandatConfie enCours = new MandatConfie(DEMANDE, EQUIPE, CONFIE, null);
            MandatConfie termine = new MandatConfie(DEMANDE, EQUIPE, CONFIE, Optional.of(CONFIE.plusSeconds(7200)));

            assertThat(enCours.jusquA()).isEmpty();
            assertThat(enCours.couvre(occurrence(Optional.of(DEMANDE), CONFIE))).isTrue();
            assertThat(enCours.couvre(occurrence(Optional.of(DEMANDE), CONFIE.minusSeconds(1)))).isFalse();
            assertThat(enCours.couvre(occurrence(Optional.of(new UUID(8, 2)), CONFIE))).isFalse();
            assertThat(enCours.couvre(occurrence(Optional.empty(), CONFIE))).isFalse();
            assertThat(termine.couvre(occurrence(Optional.of(DEMANDE), CONFIE.plusSeconds(7199)))).isTrue();
            assertThat(termine.couvre(occurrence(Optional.of(DEMANDE), CONFIE.plusSeconds(7200)))).isFalse();
            assertThat(ModeDeConfirmation.PAR_LE_PARTENAIRE.exigeUneProvenance()).isFalse();
            assertThat(ModeDeConfirmation.PAR_LE_PARTENAIRE.parametre()).isEqualTo("confirmationParLePartenaire");
        }

        private static OccurrencePrevue occurrence(Optional<UUID> demande, Instant debut) {
            return new OccurrencePrevue(new UUID(12, 1), new UUID(13, 1), ICI, EQUIPE, Optional.of(USAGER),
                    LocalDate.of(2027, 2, 1), new Intervalle(debut, debut.plusSeconds(3600)), false, Set.of(), AIDE,
                    "Domicile", Duration.ofHours(1), demande, Optional.empty());
        }
    }
}
