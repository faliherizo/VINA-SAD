package ca.vinaitsolution.telesoin.domain.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * ADR-0103 — critère 7.6 du Devis : les trois mécanismes candidats de la question 7.6 produisent chacun leur preuve —
 * la signature de l'usager scellée sur le récapitulatif signé, la position minimisée en un constat, l'appel consigné —
 * et la version d'un service rendu exige la preuve de son mécanisme, et elle seule.
 */
@DisplayName("Preuves de confirmation (critère 7.6, ADR-0103)")
class PreuvesDeConfirmationTest {

    static final Instant LE = Instant.parse("2027-03-01T15:01:00Z");
    static final String TRACE = "M 10 10 L 20 20 L 30 25 L 40 20 L 50 30 L 60 35 M 70 40 L 80 45";
    static final Coordonnees DOMICILE = new Coordonnees(46.8139, -71.2080);

    static SceauDeLaPreuve sceau(String recapitulatif) {
        return new SceauDeLaPreuve("interne", SceauDeLaPreuve.empreinteDe(recapitulatif), Optional.empty(), false, LE);
    }

    static SignatureDeLUsager signatureTracee() {
        String recapitulatif = SignatureDeLUsager.recapituler("Service : Soins infirmiers", "Louise Tremblay",
                QualiteDuSignataire.USAGER, Optional.of(new TraceManuscrite(TRACE)));
        return SignatureDeLUsager.recueillie("Louise Tremblay", QualiteDuSignataire.USAGER,
                Optional.of(new TraceManuscrite(TRACE)), recapitulatif, sceau(recapitulatif));
    }

    private static ReglesDePosition tolerant(int toleranceMetres) {
        return new ReglesDePosition(toleranceMetres, ReglesDePosition.ARRONDI_PAR_DEFAUT);
    }

    @Nested
    @DisplayName("Mécanismes")
    class Mecanismes {

        @Test
        @DisplayName("les trois candidats de la question 7.6 exigent une preuve et attendent d'être activés")
        void candidats() {
            assertThat(Arrays.stream(ModeDeConfirmation.values()).filter(ModeDeConfirmation::exigeUnePreuve))
                    .containsExactly(ModeDeConfirmation.SIGNATURE_DE_L_USAGER, ModeDeConfirmation.GEOLOCALISATION,
                            ModeDeConfirmation.APPEL_DE_CONFIRMATION)
                    .noneMatch(ModeDeConfirmation::offertParDefaut).noneMatch(ModeDeConfirmation::exigeUneProvenance);
            assertThat(Arrays.stream(ModeDeConfirmation.values()).filter(ModeDeConfirmation::offertParDefaut))
                    .containsExactly(ModeDeConfirmation.PAR_L_INTERVENANT, ModeDeConfirmation.SAISIE_ADMINISTRATIVE,
                            ModeDeConfirmation.PAR_LE_PARTENAIRE);
            assertThat(ModeDeConfirmation.GEOLOCALISATION.parametre()).isEqualTo("geolocalisationDeLIntervenant");
        }

        @Test
        @DisplayName("par défaut, l'établissement offre les mécanismes déjà en service; la tolérance de position se règle")
        void regles() {
            ReglesDesServicesRendus parDefaut = ReglesDesServicesRendus.parDefaut();
            assertThat(parDefaut.modesOfferts()).containsExactlyInAnyOrder(ModeDeConfirmation.PAR_L_INTERVENANT,
                    ModeDeConfirmation.SAISIE_ADMINISTRATIVE, ModeDeConfirmation.PAR_LE_PARTENAIRE);
            assertThat(parDefaut.position().toleranceMetres()).isEqualTo(250);
            assertThat(new ReglesDesServicesRendus(Set.of(), null, Duration.ZERO,
                    tolerant(100)).position().toleranceMetres())
                    .isEqualTo(100);
            assertThat(parDefaut.position().arrondiMetres()).isEqualTo(50);
            assertThat(new ReglesDesServicesRendus(Set.of(), null, null, null).position())
                    .isEqualTo(ReglesDePosition.parDefaut());
        }
    }

    @Nested
    @DisplayName("Signature de l'usager")
    class SignatureDeLUsagerRecueillie {

        @Test
        @DisplayName("le récapitulatif cite le service, le signataire et l'empreinte du tracé; le sceau porte sur lui")
        void tracee() {
            SignatureDeLUsager signature = signatureTracee();

            assertThat(signature.recapitulatif()).startsWith("Service : Soins infirmiers\nSignataire : Louise Tremblay "
                    + "(l'usager)\nSignature : tracé manuscrit, empreinte SHA-256 ")
                    .endsWith(new TraceManuscrite(TRACE).empreinte());
            assertThat(signature.estIntegre()).isTrue();
            assertThat(signature.mode()).isEqualTo(ModeDeConfirmation.SIGNATURE_DE_L_USAGER);
        }

        @Test
        @DisplayName("qui ne peut tracer tape son nom; un représentant signe pour l'usager")
        void nomTape() {
            String recapitulatif = SignatureDeLUsager.recapituler("Service : Aide", "  Marc Tremblay ",
                    QualiteDuSignataire.REPRESENTANT, Optional.empty());
            SignatureDeLUsager signature = SignatureDeLUsager.recueillie(" Marc Tremblay", QualiteDuSignataire.REPRESENTANT,
                    null, recapitulatif, sceau(recapitulatif));

            assertThat(recapitulatif).endsWith("Signataire : Marc Tremblay (son représentant)\nSignature : nom tapé par "
                    + "le signataire");
            assertThat(signature.nom()).isEqualTo("Marc Tremblay");
            assertThat(signature.trace()).isEmpty();
        }

        @Test
        @DisplayName("un sceau sur un autre récapitulatif est refusé; relue altérée, la signature se dit non intègre")
        void integrite() {
            String recapitulatif = SignatureDeLUsager.recapituler("Service : Aide", "Louise", QualiteDuSignataire.USAGER,
                    Optional.empty());
            assertThatThrownBy(() -> SignatureDeLUsager.recueillie("Louise", QualiteDuSignataire.USAGER,
                    Optional.empty(), recapitulatif, sceau("autre chose"))).hasMessageContaining("ne porte pas");

            SignatureDeLUsager alteree = new SignatureDeLUsager("Louise", QualiteDuSignataire.USAGER, Optional.empty(),
                    recapitulatif + " modifié", sceau(recapitulatif));
            assertThat(alteree.estIntegre()).isFalse();
        }

        @Test
        @DisplayName("nom, qualité, récapitulatif et sceau sont obligatoires")
        void obligatoires() {
            String recapitulatif = "Service : Aide";
            SceauDeLaPreuve sceau = sceau(recapitulatif);
            assertThatThrownBy(() -> new SignatureDeLUsager(" ", QualiteDuSignataire.USAGER, Optional.empty(),
                    recapitulatif, sceau)).hasMessageContaining("nom du signataire");
            assertThatThrownBy(() -> new SignatureDeLUsager(null, QualiteDuSignataire.USAGER, Optional.empty(),
                    recapitulatif, sceau)).hasMessageContaining("nom du signataire");
            assertThatThrownBy(() -> new SignatureDeLUsager("x".repeat(201), QualiteDuSignataire.USAGER,
                    Optional.empty(), recapitulatif, sceau)).hasMessageContaining("200");
            assertThatThrownBy(() -> new SignatureDeLUsager("Louise", null, Optional.empty(), recapitulatif, sceau))
                    .hasMessageContaining("qui signe");
            assertThatThrownBy(() -> new SignatureDeLUsager("Louise", QualiteDuSignataire.USAGER, Optional.empty(),
                    null, sceau)).hasMessageContaining("récapitulatif");
            assertThatThrownBy(() -> new SignatureDeLUsager("Louise", QualiteDuSignataire.USAGER, Optional.empty(),
                    " ", sceau)).hasMessageContaining("récapitulatif");
            assertThatThrownBy(() -> new SignatureDeLUsager("Louise", QualiteDuSignataire.USAGER, Optional.empty(),
                    recapitulatif, null)).hasMessageContaining("sceau");
            assertThatThrownBy(() -> SignatureDeLUsager.recapituler(" ", "Louise", QualiteDuSignataire.USAGER,
                    Optional.empty())).hasMessageContaining("vide");
            assertThatThrownBy(() -> SignatureDeLUsager.recapituler(null, "Louise", QualiteDuSignataire.USAGER,
                    Optional.empty())).hasMessageContaining("vide");
        }

        @Test
        @DisplayName("le tracé est un chemin vectoriel borné, assez long pour être une signature")
        void trace() {
            assertThat(new TraceManuscrite(TRACE).empreinte()).hasSize(64);
            assertThatThrownBy(() -> new TraceManuscrite(null)).hasMessageContaining("chemin");
            assertThatThrownBy(() -> new TraceManuscrite("<svg onload=x>")).hasMessageContaining("chemin");
            assertThatThrownBy(() -> new TraceManuscrite("M 1 1 L 2 2 L 3 3".repeat(1))).hasMessageContaining("trop court");
            String long_ = "M 1 1" + " L 100 100".repeat(2_500);
            assertThatThrownBy(() -> new TraceManuscrite(long_)).hasMessageContaining("20000");
            assertThat(QualiteDuSignataire.USAGER.enClair()).isEqualTo("l'usager");
        }
    }

    @Nested
    @DisplayName("Sceau de la preuve")
    class Sceau {

        @Test
        @DisplayName("il nomme son fournisseur, l'empreinte SHA-256 et l'instant; horodaté, il porte sa signature")
        void invariants() {
            String empreinte = SceauDeLaPreuve.empreinteDe("abc");
            assertThat(empreinte).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
            assertThat(new SceauDeLaPreuve("vinasign", empreinte, Optional.of("TUlJ"), true, LE).porteSur("abc"))
                    .isTrue();
            assertThat(new SceauDeLaPreuve("interne", empreinte, null, false, LE).porteSur("abd")).isFalse();
            assertThatThrownBy(() -> new SceauDeLaPreuve("interne", empreinte, Optional.empty(), true, LE))
                    .hasMessageContaining("horodaté");
            assertThatThrownBy(() -> new SceauDeLaPreuve(null, empreinte, Optional.empty(), false, LE))
                    .hasMessageContaining("fournisseur");
            assertThatThrownBy(() -> new SceauDeLaPreuve(" ", empreinte, Optional.empty(), false, LE))
                    .hasMessageContaining("fournisseur");
            assertThatThrownBy(() -> new SceauDeLaPreuve("interne", null, Optional.empty(), false, LE))
                    .hasMessageContaining("fournisseur");
            assertThatThrownBy(() -> new SceauDeLaPreuve("interne", "ABC", Optional.empty(), false, LE))
                    .hasMessageContaining("fournisseur");
            assertThatThrownBy(() -> new SceauDeLaPreuve("interne", empreinte, Optional.empty(), false, null))
                    .hasMessageContaining("fournisseur");
            assertThatThrownBy(() -> SceauDeLaPreuve.condenser("SHA-999", "abc"))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("SHA-999");
        }
    }

    @Nested
    @DisplayName("Géolocalisation")
    class Geolocalisation {

        @Test
        @DisplayName("à 120 m du domicile, tolérance 250 m : dans la zone, distance arrondie à 100 m")
        void dansLaZone() {
            Coordonnees aCote = new Coordonnees(46.8139 + 0.00108, -71.2080);

            PositionALaConfirmation position = PositionALaConfirmation.evaluer(aCote, 15, Optional.of(DOMICILE),
                    tolerant(250));

            assertThat(position.constat()).isEqualTo(ConstatDePosition.DANS_LA_ZONE);
            assertThat(position.distanceMetres()).contains(100);
            assertThat(position.toleranceMetres()).isEqualTo(250);
            assertThat(position.mode()).isEqualTo(ModeDeConfirmation.GEOLOCALISATION);
        }

        @Test
        @DisplayName("à 2 km : hors de la zone; la limite exacte compte dans la zone")
        void horsDeLaZone() {
            Coordonnees loin = new Coordonnees(46.8139 + 0.018, -71.2080);
            assertThat(PositionALaConfirmation.evaluer(loin, 10, Optional.of(DOMICILE), tolerant(250)).distanceMetres())
                    .contains(2_000);
            assertThat(PositionALaConfirmation.evaluer(loin, 10, Optional.of(DOMICILE), tolerant(250)).constat())
                    .isEqualTo(ConstatDePosition.HORS_DE_LA_ZONE);
            assertThat(PositionALaConfirmation.evaluer(DOMICILE, 0, Optional.of(DOMICILE), tolerant(25)).constat())
                    .isEqualTo(ConstatDePosition.DANS_LA_ZONE);
            assertThat(PositionALaConfirmation.distance(DOMICILE, DOMICILE)).isZero();
            assertThat(tolerant(250).arrondir(74)).isEqualTo(50);
            assertThat(tolerant(250).arrondir(76)).isEqualTo(100);
            PositionALaConfirmation grossie = PositionALaConfirmation.evaluer(loin, 10, Optional.of(DOMICILE),
                    new ReglesDePosition(250, 500));
            assertThat(grossie.distanceMetres()).contains(2_000);
            assertThat(grossie.arrondiMetres()).isEqualTo(500);
        }

        @Test
        @DisplayName("le pas d'arrondi se règle de 50 à 1 000 m : jamais plus fin que la minimisation évaluée")
        void arrondiReglable() {
            assertThat(new ReglesDePosition(250, 300).arrondir(440)).isEqualTo(300);
            assertThat(new ReglesDePosition(25, 1_000).arrondir(400)).isZero();
            assertThat(new ReglesDePosition(5_000, 50).toleranceMetres()).isEqualTo(5_000);
            assertThatThrownBy(() -> new ReglesDePosition(250, 49)).hasMessageContaining("arrondi");
            assertThatThrownBy(() -> new ReglesDePosition(250, 1_001)).hasMessageContaining("arrondi");
            assertThatThrownBy(() -> new PositionALaConfirmation(ConstatDePosition.HORS_DE_LA_ZONE, Optional.of(350),
                    new ReglesDePosition(250, 100))).hasMessageContaining("arrondie à 100 m");
        }

        @Test
        @DisplayName("imprécise ou sans lieu localisé, la position ne tranche pas et aucune distance ne reste")
        void neTranchePas() {
            assertThat(PositionALaConfirmation.evaluer(DOMICILE, 400, Optional.of(DOMICILE), tolerant(250)))
                    .isEqualTo(new PositionALaConfirmation(ConstatDePosition.PRECISION_INSUFFISANTE, Optional.empty(),
                            tolerant(250)));
            assertThat(PositionALaConfirmation.evaluer(DOMICILE, 5, Optional.empty(), tolerant(250)).constat())
                    .isEqualTo(ConstatDePosition.LIEU_NON_LOCALISE);
            assertThatThrownBy(() -> PositionALaConfirmation.evaluer(DOMICILE, -1, Optional.of(DOMICILE), tolerant(250)))
                    .hasMessageContaining("incertitude");
            assertThatThrownBy(() -> PositionALaConfirmation.evaluer(DOMICILE, Double.NaN, Optional.of(DOMICILE),
                    tolerant(250)))
                    .hasMessageContaining("incertitude");
            assertThatThrownBy(() -> PositionALaConfirmation.evaluer(null, 5, Optional.of(DOMICILE), tolerant(250)))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("sans position, l'appareil dit pourquoi : permission refusée ou position indisponible")
        void sansReleve() {
            assertThat(PositionALaConfirmation.sansReleve(ConstatDePosition.PERMISSION_REFUSEE,
                    tolerant(250)).distanceMetres())
                    .isEmpty();
            assertThat(PositionALaConfirmation.sansReleve(ConstatDePosition.POSITION_INDISPONIBLE,
                    tolerant(250)).constat())
                    .isEqualTo(ConstatDePosition.POSITION_INDISPONIBLE);
            assertThatThrownBy(() -> PositionALaConfirmation.sansReleve(ConstatDePosition.DANS_LA_ZONE, tolerant(250)))
                    .hasMessageContaining("pourquoi");
            assertThatThrownBy(() -> PositionALaConfirmation.sansReleve(null,
                    tolerant(250))).hasMessageContaining("pourquoi");
        }

        @Test
        @DisplayName("une distance accompagne un constat mesuré, arrondie; la tolérance reste dans ses bornes")
        void invariants() {
            assertThatThrownBy(() -> new PositionALaConfirmation(ConstatDePosition.DANS_LA_ZONE, Optional.empty(),
                    tolerant(250)))
                    .hasMessageContaining("distance");
            assertThatThrownBy(() -> new PositionALaConfirmation(ConstatDePosition.PERMISSION_REFUSEE, Optional.of(50),
                    tolerant(250))).hasMessageContaining("distance");
            assertThatThrownBy(() -> new PositionALaConfirmation(ConstatDePosition.DANS_LA_ZONE, Optional.of(120),
                    tolerant(250)))
                    .hasMessageContaining("arrondie");
            assertThatThrownBy(() -> new PositionALaConfirmation(ConstatDePosition.DANS_LA_ZONE, Optional.of(-50),
                    tolerant(250)))
                    .hasMessageContaining("arrondie");
            assertThatThrownBy(() -> new PositionALaConfirmation(ConstatDePosition.LIEU_NON_LOCALISE, null, tolerant(24)))
                    .hasMessageContaining("tolérance");
            assertThatThrownBy(() -> new PositionALaConfirmation(ConstatDePosition.LIEU_NON_LOCALISE, null,
                    tolerant(5_001)))
                    .hasMessageContaining("tolérance");
            assertThatThrownBy(() -> PositionALaConfirmation.evaluer(DOMICILE, 1, Optional.of(DOMICILE), tolerant(5_001)))
                    .hasMessageContaining("tolérance");
            assertThatThrownBy(() -> new PositionALaConfirmation(null, Optional.empty(), tolerant(250)))
                    .isInstanceOf(NullPointerException.class);
            assertThat(ConstatDePosition.LIEU_NON_LOCALISE.estDeLAppareil()).isFalse();
            assertThat(ConstatDePosition.HORS_DE_LA_ZONE.estMesure()).isTrue();
        }
    }

    @Nested
    @DisplayName("Appel de confirmation")
    class Appel {

        @Test
        @DisplayName("joint : il dit qui a répondu et ce qu'il en ressort")
        void joint() {
            AppelDeConfirmation appel = new AppelDeConfirmation(LE, true, Optional.of(" Sa fille "), " Visite faite ");

            assertThat(appel.interlocuteur()).contains("Sa fille");
            assertThat(appel.issue()).isEqualTo("Visite faite");
            assertThat(appel.mode()).isEqualTo(ModeDeConfirmation.APPEL_DE_CONFIRMATION);
        }

        @Test
        @DisplayName("non joint : sans interlocuteur, mais avec ce qui s'est passé")
        void nonJoint() {
            assertThat(new AppelDeConfirmation(LE, false, null, "Boîte vocale").interlocuteur()).isEmpty();
            assertThat(new AppelDeConfirmation(LE, false, Optional.of("  "), "Boîte vocale").interlocuteur()).isEmpty();
            assertThatThrownBy(() -> new AppelDeConfirmation(LE, false, Optional.of("Louise"), "Boîte vocale"))
                    .hasMessageContaining("n'a joint personne");
            assertThatThrownBy(() -> new AppelDeConfirmation(LE, true, Optional.empty(), "Visite faite"))
                    .hasMessageContaining("qui a répondu");
        }

        @Test
        @DisplayName("l'instant et l'issue sont obligatoires, bornés")
        void bornes() {
            assertThatThrownBy(() -> new AppelDeConfirmation(null, false, Optional.empty(), "x"))
                    .hasMessageContaining("quand");
            assertThatThrownBy(() -> new AppelDeConfirmation(LE, false, Optional.empty(), null))
                    .hasMessageContaining("ressort");
            assertThatThrownBy(() -> new AppelDeConfirmation(LE, false, Optional.empty(), "x".repeat(501)))
                    .hasMessageContaining("500");
            assertThatThrownBy(() -> new AppelDeConfirmation(LE, true, Optional.of("x".repeat(101)), "ok"))
                    .hasMessageContaining("100");
        }
    }

    @Nested
    @DisplayName("Version signée")
    class VersionSignee {

        @Test
        @DisplayName("un mécanisme à preuve exige la sienne; un mécanisme sans preuve n'en porte pas")
        void preuveDuMecanisme() {
            AppelDeConfirmation appel = new AppelDeConfirmation(LE.minusSeconds(60), true, Optional.of("Louise"), "ok");
            assertThat(new Signature("pilote", LE, ModeDeConfirmation.APPEL_DE_CONFIRMATION, Optional.empty(),
                    Optional.of(appel)).preuve()).contains(appel);
            assertThat(new Signature("inf.a", LE, ModeDeConfirmation.PAR_L_INTERVENANT, Optional.empty(), null).preuve())
                    .isEmpty();
            assertThatThrownBy(() -> new Signature("inf.a", LE, ModeDeConfirmation.SIGNATURE_DE_L_USAGER,
                    Optional.empty(), Optional.empty())).hasMessageContaining("exige sa preuve");
            assertThatThrownBy(() -> new Signature("inf.a", LE, ModeDeConfirmation.GEOLOCALISATION, Optional.empty(),
                    Optional.of(appel))).hasMessageContaining("exige sa preuve");
            assertThatThrownBy(() -> new Signature("inf.a", LE, ModeDeConfirmation.PAR_L_INTERVENANT, Optional.empty(),
                    Optional.of(appel))).hasMessageContaining("ne porte pas de preuve");
        }

        @Test
        @DisplayName("un appel se consigne après avoir eu lieu, au plus tard à la signature")
        void appelPasse() {
            AppelDeConfirmation futur = new AppelDeConfirmation(LE.plusSeconds(1), false, Optional.empty(), "x");
            assertThatThrownBy(() -> new Signature("pilote", LE, ModeDeConfirmation.APPEL_DE_CONFIRMATION,
                    Optional.empty(), Optional.of(futur))).hasMessageContaining("avant d'être consigné");
            AppelDeConfirmation pile = new AppelDeConfirmation(LE, false, Optional.empty(), "x");
            assertThat(new Signature("pilote", LE, ModeDeConfirmation.APPEL_DE_CONFIRMATION, Optional.empty(),
                    Optional.of(pile)).preuve()).isPresent();
            PositionALaConfirmation position = PositionALaConfirmation.sansReleve(ConstatDePosition.PERMISSION_REFUSEE,
                    tolerant(250));
            assertThat(new Signature("inf.a", LE, ModeDeConfirmation.GEOLOCALISATION, Optional.empty(),
                    Optional.of(position)).preuve()).contains(position);
        }

        @Test
        @DisplayName("la preuve atteste la confirmation : une correction ne se propose pas par un mécanisme à preuve")
        void correction() {
            Signature signee = new Signature("inf.a", LE, ModeDeConfirmation.SIGNATURE_DE_L_USAGER, Optional.empty(),
                    Optional.of(signatureTracee()));
            assertThat(new VersionDuServiceRendu(UUID.randomUUID(), 1, ServiceRenduTest.realise(), signee,
                    Optional.empty()).signature().preuve()).isPresent();
            assertThatThrownBy(() -> new VersionDuServiceRendu(UUID.randomUUID(), 2, ServiceRenduTest.nonRealise(),
                    signee, Optional.of("Erreur"))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("pas sa correction");
        }
    }
}
