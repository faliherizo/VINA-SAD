package ca.vinaitsolution.telesoin.application.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ServicesRendusEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SignatureElectroniqueDEssai;
import ca.vinaitsolution.telesoin.application.servicerendu.CommandePreuve.AppelConsigne;
import ca.vinaitsolution.telesoin.application.servicerendu.CommandePreuve.PositionRelevee;
import ca.vinaitsolution.telesoin.application.servicerendu.CommandePreuve.SignatureRecueillie;
import ca.vinaitsolution.telesoin.application.servicerendu.CorrigerLesServicesRendus.CommandeCorrection;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueOccurrence;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueVersion;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDePosition;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.SceauDeLaPreuve;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * ADR-0103 — critère 7.6 du Devis : les trois mécanismes candidats de la question 7.6, chacun une stratégie au
 * registre, activée par l'établissement et permise par le profil. L'usager signe sur l'appareil de l'intervenant et
 * le récapitulatif est scellé (seule l'empreinte part); la position de l'intervenant devient un constat sans
 * coordonnées; l'appel de confirmation est consigné par l'équipe. La preuve est conservée avec la confirmation et
 * montrée là où on la consulte. Aujourd'hui : mardi 2 mars 2027, 10 h à Toronto; la visite d'hier, de 9 h à 10 h.
 */
@DisplayName("Mécanismes de confirmation à preuve (critère 7.6, ADR-0103)")
class PreuvesDeConfirmationApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2027-03-02T15:00:00Z");
    private static final LocalDate HIER = LocalDate.of(2027, 3, 1);
    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));
    private static final IdentifiantEquipe NUIT = new IdentifiantEquipe(new UUID(8, 2));
    private static final String TRACE = "M 10 10 L 20 20 L 30 25 L 40 20 L 50 30 L 60 35";
    private static final Coordonnees DOMICILE = new Coordonnees(46.8139, -71.2080);
    private static final Set<String> DE_L_INTERVENANT = Set.of(AccesAuxServicesRendus.CONSULTER,
            AccesAuxServicesRendus.CONFIRMER, AccesAuxServicesRendus.PROPOSER,
            AccesAuxServicesRendus.RECUEILLIR_LA_SIGNATURE, AccesAuxServicesRendus.CONFIRMER_PAR_GEOLOCALISATION);
    private static final Set<String> DU_PILOTAGE = Set.of(AccesAuxServicesRendus.CONSULTER,
            AccesAuxServicesRendus.SAISIR, AccesAuxServicesRendus.PROPOSER, AccesAuxServicesRendus.APPROUVER,
            AccesAuxServicesRendus.CONSIGNER_UN_APPEL);

    private final ContexteAutorisation infA = new ContexteAutorisation("inf.a", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_INTERVENANT), DE_L_INTERVENANT);
    private final ContexteAutorisation infSansSignature = new ContexteAutorisation("inf.a", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_INTERVENANT), Set.of(AccesAuxServicesRendus.CONSULTER,
            AccesAuxServicesRendus.CONFIRMER));
    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE), DU_PILOTAGE);
    private final ContexteAutorisation piloteDeNuit = new ContexteAutorisation("pil.nuit", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE), DU_PILOTAGE).avecPortee(DU_PILOTAGE);

    private ReferentielsDEssai referentiels;
    private ServicesRendusEnMemoire.Occurrences occurrences;
    private SignatureElectroniqueDEssai fournisseur;
    private final List<String> empreintesTransmises = new ArrayList<>();
    private final Map<String, Coordonnees> lieux = new java.util.HashMap<>(Map.of("12 rue des Érables", DOMICILE));
    private ReglesDesServicesRendus regles = new ReglesDesServicesRendus(EnumSet.allOf(ModeDeConfirmation.class), null,
            null);
    private ConfirmerLesServicesRendus confirmer;
    private CorrigerLesServicesRendus corriger;
    private IdentifiantUsager louise;
    private OccurrencePrevue visite;

    @BeforeEach
    void preparer() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(SAD, ICI, "UNITE-1", "Équipe SAD", Set.of("inf.a", "pilote")));
        organisation.enregistrerEquipe(Equipe.constituer(NUIT, ICI, "UNITE-1", "Nuit", Set.of("pil.nuit")));
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(usager);
        louise = usager.identifiant();
        referentiels = new ReferentielsDEssai();
        occurrences = new ServicesRendusEnMemoire.Occurrences();
        fournisseur = new SignatureElectroniqueDEssai(Clock.fixed(MAINTENANT, TORONTO));
        AtomicLong compteur = new AtomicLong();
        SourcesDesServicesRendus sources = new SourcesDesServicesRendus(new ServicesRendusEnMemoire.Services(),
                new SourcesDesServicesRendus.Ailleurs(occurrences, new ServicesRendusEnMemoire.Autorisations(),
                        new ServicesRendusEnMemoire.Premieres(), organisation, usagers,
                        new ServicesRendusEnMemoire.Mandats()),
                referentiels.consultation(), etablissement -> Clock.fixed(MAINTENANT, TORONTO),
                () -> new UUID(0xC8, compteur.incrementAndGet()), etablissement -> regles);
        OutilsDesPreuves outils = new OutilsDesPreuves((etablissement, empreinte) -> {
            empreintesTransmises.add(empreinte);
            SceauElectronique sceau = fournisseur.sceller(new EmpreinteDuContenu(empreinte));
            return new SceauDeLaPreuve(sceau.fournisseur(), sceau.empreinte().hex(), sceau.signature(),
                    sceau.horodate(), sceau.scelleLe());
        }, (etablissement, lieu) -> Optional.ofNullable(lieux.get(lieu)));
        confirmer = new ConfirmerLesServicesRendus(sources, outils);
        corriger = new CorrigerLesServicesRendus(sources, outils);
        visite = occurrences.prevoir(prevue(SAD, Optional.of(louise), "12 rue des Érables"));
    }

    private OccurrencePrevue prevue(IdentifiantEquipe equipe, Optional<IdentifiantUsager> usager, String lieu) {
        Instant depart = HIER.atTime(9, 0).atZone(TORONTO).toInstant();
        return new OccurrencePrevue(UUID.randomUUID(), UUID.randomUUID(), ICI, equipe, usager, HIER,
                new Intervalle(depart, depart.plus(Duration.ofHours(1))), false, Set.of("inf.a"),
                new IdentifiantValeur(valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS")), lieu,
                Duration.ofHours(1), Optional.empty(), Optional.empty());
    }

    private UUID valeur(String type, String code) {
        return referentiels.valeur(ICI, type, code);
    }

    private CommandeConstat realise(ModeDeConfirmation mode, CommandePreuve preuve) {
        return new CommandeConstat(mode, null, valeur(ReferentielsDesServicesRendus.STATUT, "REALISE"), null,
                HIER.atTime(9, 5), HIER.atTime(9, 55), null, null, List.of(), null, null, preuve);
    }

    private VueVersion confirmation(ContexteAutorisation qui, ModeDeConfirmation mode, CommandePreuve preuve) {
        return confirmer.confirmer(qui, visite.identifiant().toString(), realise(mode, preuve)).serviceRendu()
                .versions().getFirst();
    }

    private static CommandePreuve signee(String signataire, String qualite, String trace) {
        return new CommandePreuve(new SignatureRecueillie(signataire, qualite, trace), null, null);
    }

    private static CommandePreuve position(Double latitude, Double longitude, Double precision, String indisponible) {
        return new CommandePreuve(null, new PositionRelevee(latitude, longitude, precision, indisponible), null);
    }

    private static CommandePreuve appel(LocalDateTime le, Boolean joint, String interlocuteur, String issue) {
        return new CommandePreuve(null, null, new AppelConsigne(le, joint, interlocuteur, issue));
    }

    @Nested
    @DisplayName("Activation par l'établissement et par profil")
    class Activation {

        @Test
        @DisplayName("par défaut, aucun mécanisme à preuve n'est offert : l'établissement les active un à un")
        void desactivesParDefaut() {
            regles = ReglesDesServicesRendus.parDefaut();
            assertThat(confirmer.consulter(infA, visite.identifiant().toString()).mecanismes())
                    .containsExactly("PAR_L_INTERVENANT");
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.SIGNATURE_DE_L_USAGER,
                    signee("Louise Tremblay", "USAGER", TRACE))).hasMessageContaining("n'est pas offert");

            regles = ReglesDesServicesRendusDeLEtablissement.lire(new ConfigurationDeModule(
                    new CleDeModule(ReglesDesServicesRendusDeLEtablissement.MODULE), new TreeMap<>(Map.of(
                    "signatureDeLUsager", "true", "geolocalisationDeLIntervenant", "true",
                    ReglesDesServicesRendusDeLEtablissement.TOLERANCE_DE_GEOLOCALISATION, "100",
                    ReglesDesServicesRendusDeLEtablissement.ARRONDI_DE_LA_DISTANCE, "200"))));
            assertThat(regles.position().toleranceMetres()).isEqualTo(100);
            assertThat(regles.position().arrondiMetres()).isEqualTo(200);
            assertThat(confirmer.consulter(infA, visite.identifiant().toString()).mecanismes()).containsExactly(
                    "PAR_L_INTERVENANT", "SIGNATURE_DE_L_USAGER", "GEOLOCALISATION");
        }

        @Test
        @DisplayName("chaque mécanisme se permet par profil : l'intervenant signe et géolocalise, le pilotage appelle")
        void parProfil() {
            assertThat(confirmer.consulter(infA, visite.identifiant().toString()).mecanismes()).containsExactly(
                    "PAR_L_INTERVENANT", "SIGNATURE_DE_L_USAGER", "GEOLOCALISATION");
            assertThat(confirmer.consulter(infSansSignature, visite.identifiant().toString()).mecanismes())
                    .containsExactly("PAR_L_INTERVENANT");
            assertThat(confirmer.consulter(pilote, visite.identifiant().toString()).mecanismes())
                    .containsExactly("SAISIE_ADMINISTRATIVE", "APPEL_DE_CONFIRMATION");
            assertThatThrownBy(() -> confirmation(infSansSignature, ModeDeConfirmation.SIGNATURE_DE_L_USAGER,
                    signee("Louise", "USAGER", TRACE))).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("recueillir sa signature");
            assertThatThrownBy(() -> confirmation(infSansSignature, ModeDeConfirmation.GEOLOCALISATION,
                    position(46.0, -71.0, 5.0, null))).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("géolocalisation");
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.APPEL_DE_CONFIRMATION,
                    appel(HIER.atTime(18, 0), false, null, "x"))).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("appel de confirmation");
        }

        @Test
        @DisplayName("selon le contexte : sans usager, ni signature ni appel; hors de sa portée d'équipe, pas d'appel")
        void selonLeContexte() {
            OccurrencePrevue coordination = occurrences.prevoir(prevue(NUIT, Optional.empty(), "Bureau"));
            assertThat(confirmer.consulter(piloteDeNuit, coordination.identifiant().toString()).mecanismes())
                    .containsExactly("SAISIE_ADMINISTRATIVE");
            OccurrencePrevue sansUsager = occurrences.prevoir(prevue(SAD, Optional.empty(), "Bureau"));
            assertThat(confirmer.consulter(infA, sansUsager.identifiant().toString()).mecanismes())
                    .containsExactly("PAR_L_INTERVENANT", "GEOLOCALISATION");
            OccurrencePrevue deNuit = occurrences.prevoir(prevue(NUIT, Optional.of(louise), "Bureau"));
            assertThat(confirmer.consulter(piloteDeNuit, deNuit.identifiant().toString()).mecanismes())
                    .containsExactly("SAISIE_ADMINISTRATIVE", "APPEL_DE_CONFIRMATION");
        }
    }

    @Nested
    @DisplayName("Signature de l'usager")
    class Signature {

        @Test
        @DisplayName("tracée sur l'appareil : le récapitulatif signé est scellé, seule son empreinte part")
        void tracee() {
            VueVersion version = confirmation(infA, ModeDeConfirmation.SIGNATURE_DE_L_USAGER,
                    signee("Louise Tremblay", "USAGER", TRACE));

            var signature = version.preuve().signature();
            assertThat(version.mecanisme()).isEqualTo("SIGNATURE_DE_L_USAGER");
            assertThat(version.preuve().position()).isNull();
            assertThat(signature.signataire()).isEqualTo("Louise Tremblay");
            assertThat(signature.qualite()).isEqualTo("USAGER");
            assertThat(signature.trace()).isEqualTo(TRACE);
            assertThat(signature.recapitulatif()).contains("Usager : Tremblay, Louise", "Statut : Realise",
                    "Période : de 2027-03-01T09:05 à 2027-03-01T09:55 (50 min)", "Lieu : 12 rue des Érables",
                    "Intervenant : inf.a", "Signataire : Louise Tremblay (l'usager)", "tracé manuscrit, empreinte");
            assertThat(signature.fournisseur()).isEqualTo(SignatureElectroniqueDEssai.FOURNISSEUR);
            assertThat(signature.horodate()).isTrue();
            assertThat(signature.integre()).isTrue();
            assertThat(signature.scelleLe()).isEqualTo(MAINTENANT);
            assertThat(empreintesTransmises).as("seule l'empreinte du récapitulatif est transmise")
                    .containsExactly(signature.empreinte());
            assertThat(version.preuve().appel()).isNull();
        }

        @Test
        @DisplayName("qui ne peut tracer tape son nom; un représentant signe pour l'usager; le motif est récapitulé")
        void nomTape() {
            CommandeConstat nonRealise = new CommandeConstat(ModeDeConfirmation.SIGNATURE_DE_L_USAGER, null,
                    valeur(ReferentielsDesServicesRendus.STATUT, "REFUSE"), null, null, null, null, null, null,
                    valeur(ReferentielsDesServicesRendus.MOTIF, "AUTRE"), "Préfère demain",
                    signee("Marc Tremblay", "REPRESENTANT", "  "));
            var signature = confirmer.confirmer(infA, visite.identifiant().toString(), nonRealise).serviceRendu()
                    .versions().getFirst().preuve().signature();

            assertThat(signature.trace()).isNull();
            assertThat(signature.recapitulatif()).contains("Motif : ", "— Préfère demain")
                    .doesNotContain("Période").endsWith("nom tapé par le signataire");
        }

        @Test
        @DisplayName("sans signature, signataire inconnu ou tracé invalide : refusé, rien n'est scellé")
        void refus() {
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.SIGNATURE_DE_L_USAGER, null))
                    .hasMessageContaining("Faites signer");
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.SIGNATURE_DE_L_USAGER,
                    position(1.0, 1.0, 1.0, null))).hasMessageContaining("Faites signer");
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.SIGNATURE_DE_L_USAGER,
                    signee("Louise", "VOISIN", TRACE))).hasMessageContaining("qui signe");
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.SIGNATURE_DE_L_USAGER,
                    signee("Louise", null, TRACE))).hasMessageContaining("qui signe");
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.SIGNATURE_DE_L_USAGER,
                    signee("Louise", "USAGER", "M 1 1"))).hasMessageContaining("trop court");
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.SIGNATURE_DE_L_USAGER,
                    signee(" ", "USAGER", TRACE))).hasMessageContaining("nom du signataire");
            assertThat(empreintesTransmises).isEmpty();
            assertThat(confirmer.consulter(infA, visite.identifiant().toString()).serviceRendu()).isNull();
        }

        @Test
        @DisplayName("fournisseur de signature injoignable : rien n'est confirmé, la personne réessaie")
        void fournisseurInjoignable() {
            fournisseur.rendreIndisponible();
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.SIGNATURE_DE_L_USAGER,
                    signee("Louise", "USAGER", TRACE))).isInstanceOf(SignatureElectroniqueIndisponible.class);
            assertThat(confirmer.consulter(infA, visite.identifiant().toString()).serviceRendu()).isNull();
        }
    }

    @Nested
    @DisplayName("Géolocalisation de l'intervenant")
    class Geolocalisation {

        @Test
        @DisplayName("sur place : dans la zone, distance arrondie, sans aucune coordonnée conservée")
        void dansLaZone() {
            VueVersion version = confirmation(infA, ModeDeConfirmation.GEOLOCALISATION,
                    position(46.8139 + 0.00108, -71.2080, 12.0, null));

            assertThat(version.preuve().position().constat()).isEqualTo("DANS_LA_ZONE");
            assertThat(version.preuve().position().distanceMetres()).isEqualTo(100);
            assertThat(version.preuve().position().toleranceMetres()).isEqualTo(250);
            assertThat(version.preuve().toString()).doesNotContain("46.8", "-71.2");
        }

        @Test
        @DisplayName("loin du lieu : hors de la zone; à la tolérance de l'établissement")
        void horsDeLaZone() {
            regles = new ReglesDesServicesRendus(EnumSet.allOf(ModeDeConfirmation.class), null, null,
                    new ReglesDePosition(50, 50));
            VueVersion version = confirmation(infA, ModeDeConfirmation.GEOLOCALISATION,
                    position(46.8139 + 0.00108, -71.2080, 12.0, null));
            assertThat(version.preuve().position().constat()).isEqualTo("HORS_DE_LA_ZONE");
            assertThat(version.preuve().position().toleranceMetres()).isEqualTo(50);
        }

        @Test
        @DisplayName("permission refusée à l'appareil : la confirmation passe, le refus est consigné")
        void permissionRefusee() {
            VueVersion version = confirmation(infA, ModeDeConfirmation.GEOLOCALISATION,
                    position(null, null, null, "PERMISSION_REFUSEE"));
            assertThat(version.preuve().position().constat()).isEqualTo("PERMISSION_REFUSEE");
            assertThat(version.preuve().position().distanceMetres()).isNull();
        }

        @Test
        @DisplayName("le lieu de la réalisation, s'il diffère, est celui comparé; introuvable, rien n'est inventé")
        void lieuNonLocalise() {
            CommandeConstat ailleurs = new CommandeConstat(ModeDeConfirmation.GEOLOCALISATION, null,
                    valeur(ReferentielsDesServicesRendus.STATUT, "REALISE"), null, HIER.atTime(9, 5),
                    HIER.atTime(9, 55), null, "Chez sa fille", List.of(), null, null, position(46.8, -71.2, 5.0, null));
            assertThat(confirmer.confirmer(infA, visite.identifiant().toString(), ailleurs).serviceRendu().versions()
                    .getFirst().preuve().position().constat()).isEqualTo("LIEU_NON_LOCALISE");
        }

        @Test
        @DisplayName("sans position ni raison, raison inconnue ou coordonnées hors bornes : refusé")
        void refus() {
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.GEOLOCALISATION, null))
                    .hasMessageContaining("Relevez votre position");
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.GEOLOCALISATION,
                    position(46.8, null, 5.0, null))).hasMessageContaining("latitude, sa longitude");
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.GEOLOCALISATION,
                    position(46.8, -71.2, null, null))).hasMessageContaining("incertitude");
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.GEOLOCALISATION,
                    position(null, -71.2, 5.0, null))).hasMessageContaining("latitude");
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.GEOLOCALISATION,
                    position(null, null, null, "EN_PANNE"))).hasMessageContaining("pourquoi");
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.GEOLOCALISATION,
                    position(null, null, null, "DANS_LA_ZONE"))).hasMessageContaining("pourquoi");
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.GEOLOCALISATION,
                    position(95.0, -71.2, 5.0, null))).hasMessageContaining("latitude");
        }
    }

    @Nested
    @DisplayName("Appel de confirmation")
    class Appel {

        @Test
        @DisplayName("le pilotage consigne l'appel : quand, joint, avec qui, ce qu'il en ressort")
        void joint() {
            VueVersion version = confirmation(pilote, ModeDeConfirmation.APPEL_DE_CONFIRMATION,
                    appel(HIER.atTime(16, 30), true, "Louise", "Visite faite, satisfaite"));

            assertThat(version.auteur()).isEqualTo("pilote");
            assertThat(version.preuve().appel().appeleLe()).isEqualTo(HIER.atTime(16, 30));
            assertThat(version.preuve().appel().joint()).isTrue();
            assertThat(version.preuve().appel().interlocuteur()).isEqualTo("Louise");
            assertThat(version.preuve().appel().issue()).isEqualTo("Visite faite, satisfaite");
        }

        @Test
        @DisplayName("non joint : consigné sans interlocuteur; ni à venir, ni incomplet")
        void nonJointEtRefus() {
            assertThatThrownBy(() -> confirmation(pilote, ModeDeConfirmation.APPEL_DE_CONFIRMATION, null))
                    .hasMessageContaining("Consignez l'appel");
            assertThatThrownBy(() -> confirmation(pilote, ModeDeConfirmation.APPEL_DE_CONFIRMATION,
                    appel(null, true, "Louise", "ok"))).hasMessageContaining("quand");
            assertThatThrownBy(() -> confirmation(pilote, ModeDeConfirmation.APPEL_DE_CONFIRMATION,
                    appel(HIER.atTime(16, 0), null, null, "ok"))).hasMessageContaining("joint");
            assertThatThrownBy(() -> confirmation(pilote, ModeDeConfirmation.APPEL_DE_CONFIRMATION,
                    appel(HIER.plusDays(1).atTime(11, 0), false, null, "ok"))).hasMessageContaining("avant d'être");

            VueVersion version = confirmation(pilote, ModeDeConfirmation.APPEL_DE_CONFIRMATION,
                    appel(HIER.atTime(16, 0), false, null, "Boîte vocale, message laissé"));
            assertThat(version.preuve().appel().interlocuteur()).isNull();
        }
    }

    @Nested
    @DisplayName("Avec les autres mécanismes")
    class AvecLesAutres {

        @Test
        @DisplayName("une preuve transmise à un mécanisme qui n'en porte pas est refusée; la confirmation sans preuve reste")
        void sansPreuve() {
            assertThatThrownBy(() -> confirmation(infA, ModeDeConfirmation.PAR_L_INTERVENANT,
                    position(46.8, -71.2, 5.0, null))).hasMessageContaining("ne porte pas de preuve");
            assertThat(confirmation(infA, ModeDeConfirmation.PAR_L_INTERVENANT, null).preuve()).isNull();
        }

        @Test
        @DisplayName("une correction se propose par un mécanisme sans preuve; la preuve de la confirmation reste")
        void correction() {
            VueOccurrence vue = confirmer.confirmer(infA, visite.identifiant().toString(),
                    realise(ModeDeConfirmation.SIGNATURE_DE_L_USAGER, signee("Louise", "USAGER", TRACE)));
            String service = vue.serviceRendu().identifiant();
            assertThat(vue.peutProposer()).isTrue();
            CommandeConstat parSignature = new CommandeConstat(ModeDeConfirmation.SIGNATURE_DE_L_USAGER, null,
                    valeur(ReferentielsDesServicesRendus.STATUT, "PARTIELLEMENT_REALISE"), null, HIER.atTime(9, 5),
                    HIER.atTime(9, 35), null, null, List.of(), valeur(ReferentielsDesServicesRendus.MOTIF, "AUTRE"),
                    "Écourtée", signee("Louise", "USAGER", TRACE));
            assertThatThrownBy(() -> corriger.proposer(infA, service, new CommandeCorrection(parSignature, "Écourtée")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("pas sa correction");

            CommandeConstat parLIntervenant = new CommandeConstat(ModeDeConfirmation.PAR_L_INTERVENANT, null,
                    valeur(ReferentielsDesServicesRendus.STATUT, "PARTIELLEMENT_REALISE"), null, HIER.atTime(9, 5),
                    HIER.atTime(9, 35), null, null, List.of(), valeur(ReferentielsDesServicesRendus.MOTIF, "AUTRE"),
                    "Écourtée");
            VueOccurrence corrigee = corriger.proposer(infA, service, new CommandeCorrection(parLIntervenant,
                    "Écourtée"));
            assertThat(corrigee.serviceRendu().versions().getFirst().preuve().signature()).isNotNull();
            assertThat(corrigee.serviceRendu().versions().getLast().preuve()).isNull();
        }

        @Test
        @DisplayName("seuls des mécanismes à preuve offerts : rien à corriger par eux")
        void seulementAPreuve() {
            regles = new ReglesDesServicesRendus(Set.of(ModeDeConfirmation.GEOLOCALISATION), null, null);
            VueOccurrence vue = confirmer.confirmer(infA, visite.identifiant().toString(),
                    realise(ModeDeConfirmation.GEOLOCALISATION, position(null, null, null, "POSITION_INDISPONIBLE")));
            assertThat(vue.mecanismes()).containsExactly("GEOLOCALISATION");
            assertThat(vue.peutProposer()).isFalse();
        }
    }

    @Test
    @DisplayName("les outils des preuves sont obligatoires à la composition")
    void sansOutils() {
        assertThatThrownBy(() -> new OutilsDesPreuves(null, (etablissement, lieu) -> Optional.empty()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new OutilsDesPreuves((etablissement, empreinte) -> null, null))
                .isInstanceOf(NullPointerException.class);
    }
}
