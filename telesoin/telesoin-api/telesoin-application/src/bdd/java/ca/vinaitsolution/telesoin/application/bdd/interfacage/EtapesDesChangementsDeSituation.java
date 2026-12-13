package ca.vinaitsolution.telesoin.application.bdd.interfacage;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ComptesAuxChangementsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.interfacage.GererLesChangementsDeSituation;
import ca.vinaitsolution.telesoin.application.interfacage.MoteurHl7;
import ca.vinaitsolution.telesoin.application.interfacage.SignalerLesChangementsDeSituation;
import ca.vinaitsolution.telesoin.application.interfacage.SuivreLesInterfaces;
import ca.vinaitsolution.telesoin.application.planification.SuspendreLesServices;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.FluxHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.ReglesDesSituations;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Étapes de « Changements de situation reçus par HL7 v2 » (US-409, CE-01 à CE-07), de leur annulation (US-465) et du
 * transfert et du congé temporaire (US-621, ADR-0232), sur le moteur d'interface, le traitement des ADT et la décision
 * de l'équipe, avec des doubles en mémoire (ADR-0063).
 */
public class EtapesDesChangementsDeSituation {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final IdentifiantValeur ICLSC = new IdentifiantValeur(UUID.randomUUID());
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil.roy", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));

    private final InterfacesEnMemoire.Messages journal = new InterfacesEnMemoire.Messages();
    private final InterfacesEnMemoire.Changements changements = new InterfacesEnMemoire.Changements();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final Map<IdentifiantSource, IdentifiantUsager> porteurs = new HashMap<>();
    private final Map<String, IdentifiantUsager> parPrenom = new HashMap<>();
    private final Clock horloge = Clock.fixed(MAINTENANT, FUSEAU);
    private FluxHl7 flux;
    private MoteurHl7 moteur;
    private SuivreLesInterfaces suivre;
    private GererLesChangementsDeSituation gerer;
    private String accuse;
    private RuntimeException refus;

    @Etantdonné("le flux {string} qui autorise {string}")
    public void flux(String code, String source) {
        flux = new FluxHl7(code, ICI, Set.of(source));
        ValeurDeReferentiel systeme = new ValeurDeReferentiel(ICLSC, ICI, "systeme-source", "ICLSC",
                Libelles.francais("I-CLSC"), 1, true, null, new TreeMap<>(), null);
        SignalerLesChangementsDeSituation signaler = new SignalerLesChangementsDeSituation(
                new SignalerLesChangementsDeSituation.Registres(changements,
                        (contexte, identifiant) -> Optional.ofNullable(porteurs.get(identifiant)),
                        etablissement -> List.of(systeme)),
                new SignalerLesChangementsDeSituation.Reglages(etablissement -> ReglesDesSituations.PAR_DEFAUT,
                        etablissement -> FUSEAU), new ComptesAuxChangementsEnMemoire(), UUID::randomUUID);
        ContinuiteEnMemoire.Transaction transaction = new ContinuiteEnMemoire.Transaction();
        moteur = new MoteurHl7(new MoteurHl7.Journal(journal, new InterfacesEnMemoire.Chiffrement(), transaction,
                new InterfacesEnMemoire.Compteur()), new MoteurHl7.Traitements(List.of(signaler),
                etablissement -> true, etablissement -> FUSEAU), horloge, UUID::randomUUID);
        suivre = new SuivreLesInterfaces(new SuivreLesInterfaces.Sources(journal, new InterfacesEnMemoire.Chiffrement(),
                List.of(flux), etablissement -> 24L, java.util.Map.of()), moteur, horloge);
        PorteeDAccesAuDossier toutLEtablissement = new PorteeDAccesAuDossier() {
            @Override
            public UsagerInscrit exigerLEcriture(ContexteAutorisation contexte, String permission,
                                                 IdentifiantUsager usager) {
                exiger(contexte, permission, usager);
                // Ces essais ne portent pas sur l'établissement de l'usager (C-2026-006) : tout usager y est inscrit.
                return UsagerInscrit.exiger(contexte, usager, (session, vise) -> true);
            }

            @Override
            public void exigerLAcces(ContexteAutorisation contexte, IdentifiantUsager usager,
                                     AccesAuDossier.Action action) {
                // Le pilote voit tout l'établissement : la portée d'équipe a ses propres essais.
            }

            @Override
            public void exiger(ContexteAutorisation contexte, String permission, IdentifiantUsager usager) {
                // Idem.
            }
        };
        gerer = new GererLesChangementsDeSituation(new GererLesChangementsDeSituation.Sources(changements, usagers,
                toutLEtablissement, transaction), (contexte, usager, commande) -> UUID.randomUUID(), horloge);
    }

    @Etantdonné("{word}, qui porte l'identifiant source {string}")
    public void usagerQuiPorte(String prenom, String identifiant) {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie(
                "Louise".equals(prenom) ? "TREL48531216" : "GAGP48531216"), "Tremblay", prenom,
                LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "essai");
        usagers.enregistrer(usager);
        parPrenom.put(prenom, usager.identifiant());
        porteurs.put(new IdentifiantSource(ICLSC, identifiant), usager.identifiant());
    }

    @Etantdonné("{string} a envoyé l'admission {string} du patient {string}")
    @Quand("{string} envoie l'admission {string} du patient {string}")
    public void envoie(String source, String identifiant, String patient) {
        accuse = moteur.recevoir(flux, "MSH|^~\\&|" + source + "|CHU|TELESOIN|CN|20270301095900||ADT^A01|" + identifiant
                + "|P|2.5\rPID|1||" + patient + "^^^ICLSC^MR\rPV1|1|I\r");
    }

    @Etantdonné("{string} a envoyé {string} {string} du patient {string} pour le séjour {string}")
    @Quand("{string} envoie {string} {string} du patient {string} pour le séjour {string}")
    public void envoiePourLeSejour(String source, String evenement, String identifiant, String patient, String sejour) {
        boolean sortie = evenement.endsWith("3");
        accuse = moteur.recevoir(flux, "MSH|^~\\&|" + source + "|CHU|TELESOIN|CN|20270301095900||ADT^" + evenement + "|"
                + identifiant + "|P|2.5\rPID|1||" + patient + "^^^ICLSC^MR\rPV1|1|I" + "|".repeat(17) + sejour
                + (sortie ? "|".repeat(17) + "01" : "") + "\r");
    }

    @Etantdonné("{string} a envoyé {string} {string} du patient {string} vers une unité {string} pour le séjour {string}")
    @Quand("{string} envoie {string} {string} du patient {string} vers une unité {string} pour le séjour {string}")
    public void envoieVersUneUnite(String source, String evenement, String identifiant, String patient, String type,
                                   String sejour) {
        accuse = moteur.recevoir(flux, "MSH|^~\\&|" + source + "|CHU|TELESOIN|CN|20270301095900||ADT^" + evenement + "|"
                + identifiant + "|P|2.5\rPID|1||" + patient + "^^^ICLSC^MR\rPV1|1|I" + "|".repeat(16) + type + "|"
                + sejour + "\r");
    }

    @Alors("le message {string} est traité et dit {string}")
    public void traiteEtDit(String identifiant, String extrait) {
        assertThat(message(identifiant).statut().name()).isEqualTo("TRAITE");
        assertThat(message(identifiant).dernier().description()).contains(extrait);
    }

    @Alors("un changement {string} de {word} attend la décision de l'équipe, sans suspension proposée")
    public void changementSansSuspension(String nature, String prenom) {
        assertThat(gerer.changements(PILOTE, true)).singleElement().satisfies(vue -> {
            assertThat(vue.libelleNature()).isEqualTo(nature);
            assertThat(vue.usager()).isEqualTo(parPrenom.get(prenom).valeur().toString());
            assertThat(vue.proposeUneSuspension()).isFalse();
        });
    }

    @Quand("{string} envoie l'annulation {string} d'une visite externe du patient {string}")
    public void annuleUneVisite(String source, String identifiant, String patient) {
        accuse = moteur.recevoir(flux, "MSH|^~\\&|" + source + "|CHU|TELESOIN|CN|20270301095900||ADT^A11|" + identifiant
                + "|P|2.5\rPID|1||" + patient + "^^^ICLSC^MR\rPV1|1|O\r");
    }

    @Quand("le pilote écarte le changement de Louise avec le motif {string}")
    public void ecarte(String motif) {
        gerer.ecarter(PILOTE, changementDe("Louise").identifiant(), motif);
    }

    @Quand("le pilote prend acte de l'annulation sans motif")
    public void prendActeSansMotif() {
        try {
            gerer.prendreActe(PILOTE, changementDe("Louise").identifiant(), " ");
        } catch (RegleMetierViolee refusee) {
            refus = refusee;
        }
    }

    @Quand("le pilote prend acte de l'annulation avec le motif {string}")
    public void prendActe(String motif) {
        gerer.prendreActe(PILOTE, changementDe("Louise").identifiant(), motif);
    }

    @Alors("le changement de Louise est annulé par {string} et reste à traiter")
    public void annule(String source) {
        assertThat(gerer.changements(PILOTE, true)).singleElement().satisfies(vue -> {
            assertThat(vue.annulation().source()).isEqualTo(source);
            assertThat(vue.annulation().motif()).isNull();
        });
    }

    @Alors("suspendre le changement de Louise est refusé par la règle {string}")
    public void suspendreRefuse(String extrait) {
        org.assertj.core.api.Assertions.assertThatThrownBy(this::suspend).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining(extrait);
    }

    @Alors("le changement de Louise n'est pas annulé")
    public void pasAnnule() {
        assertThat(changementDe("Louise").annulation()).isEmpty();
    }

    @Quand("le pilote reprend le message {string}")
    public void reprend(String identifiant) {
        suivre.reprendre(PILOTE, message(identifiant).identifiant());
    }

    @Quand("le pilote suspend les services du changement de Louise")
    public void suspend() {
        gerer.suspendre(PILOTE, changementDe("Louise").identifiant(), new SuspendreLesServices.CommandeSuspension(
                UUID.randomUUID(), "Hospitalisée", LocalDate.of(2027, 3, 2), null, List.of()));
    }

    @Quand("le pilote écarte le changement de Louise sans motif")
    public void ecarteSansMotif() {
        try {
            gerer.ecarter(PILOTE, changementDe("Louise").identifiant(), " ");
        } catch (RegleMetierViolee refusee) {
            refus = refusee;
        }
    }

    @Alors("l'accusé est {string}")
    public void accuse(String code) {
        assertThat(accuse).contains("\rMSA|" + code + "|");
    }

    @Alors("l'accusé est {string} avec l'erreur {string} au segment {string}")
    public void accuseEnErreur(String code, String erreur, String segment) {
        accuse(code);
        assertThat(accuse).contains("ERR|" + segment + "^1^^" + erreur + "&");
    }

    @Alors("l'accusé est {string} et dit {string}")
    public void accuseQuiDit(String code, String extrait) {
        accuse(code);
        assertThat(accuse).contains(extrait);
    }

    @Alors("le message {string} compte {int} doublon")
    public void doublons(String identifiant, int nombre) {
        assertThat(message(identifiant).doublons()).isEqualTo(nombre);
    }

    @Alors("le message {string} est {string}")
    public void statut(String identifiant, String statut) {
        assertThat(message(identifiant).statut().name()).isEqualTo(statut);
    }

    @Alors("un changement {string} de {word} attend la décision de l'équipe")
    public void changementAttendu(String nature, String prenom) {
        assertThat(gerer.changements(PILOTE, true)).anySatisfy(vue -> {
            assertThat(vue.libelleNature()).isEqualTo(nature);
            assertThat(vue.usager()).isEqualTo(parPrenom.get(prenom).valeur().toString());
        });
    }

    @Alors("{int} changement de situation attend la décision de l'équipe")
    public void nombreDeChangements(int nombre) {
        assertThat(gerer.changements(PILOTE, true)).hasSize(nombre);
    }

    @Alors("aucun changement de situation n'attend de décision")
    public void aucunChangement() {
        assertThat(gerer.changements(PILOTE, true)).isEmpty();
    }

    @Alors("le changement de Louise est décidé {string} et nomme la suspension")
    public void decide(String issue) {
        ChangementDeSituation decide = changements.changements.get(changementDe("Louise").identifiant());
        assertThat(decide.decision().orElseThrow().issue().name()).isEqualTo(issue);
        assertThat(decide.decision().orElseThrow().suspension()).isPresent();
    }

    @Alors("côté situations, le geste est refusé par la règle {string}")
    public void refuse(String extrait) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(extrait);
    }

    private MessageDInterface message(String identifiant) {
        return journal.messages.values().stream()
                .filter(message -> message.provenance().identifiantDeMessage().equals(identifiant)).findFirst()
                .orElseThrow();
    }

    private ChangementDeSituation changementDe(String prenom) {
        return changements.changements.values().stream()
                .filter(changement -> changement.usager().equals(parPrenom.get(prenom))).findFirst().orElseThrow();
    }
}
