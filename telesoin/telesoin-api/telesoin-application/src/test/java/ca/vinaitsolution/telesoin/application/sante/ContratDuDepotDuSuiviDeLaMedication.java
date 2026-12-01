package ca.vinaitsolution.telesoin.application.sante;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.AddendumDeCorrection;
import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotAdministrationsDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotObservationsDeLaMedication;
import ca.vinaitsolution.telesoin.domain.sante.IssueDAdministration;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports {@link DepotAdministrationsDeMedicament} et {@link DepotObservationsDeLaMedication} (ADR-0176),
 * exécuté contre chaque implémentation — en mémoire et JDBC sur PostgreSQL — pour qu'elles se substituent l'une à
 * l'autre (LSP) : une consignation se relit à l'identique, facultatifs compris; rien ne franchit l'usager ni
 * l'établissement; une prise ne se documente et une consignation ne se corrige qu'une fois, avec le même refus.
 */
public abstract class ContratDuDepotDuSuiviDeLaMedication {

    /** Au millième de seconde : la précision commune aux deux implémentations. */
    private static final Instant LE = Instant.parse("2026-12-01T14:00:00.123Z").truncatedTo(ChronoUnit.MILLIS);

    protected abstract DepotAdministrationsDeMedicament administrations();

    protected abstract DepotObservationsDeLaMedication observations();

    /** Un établissement neuf, où les dépôts n'ont encore rien. */
    protected abstract IdentifiantEtablissement etablissement();

    /** Un usager inscrit dans cet établissement. */
    protected abstract IdentifiantUsager usager(IdentifiantEtablissement etablissement);

    /** Une ligne du profil médicamenteux de cet usager. */
    protected abstract UUID medicament(IdentifiantEtablissement etablissement, IdentifiantUsager usager);

    /** Une voie d'administration de cet établissement. */
    protected abstract IdentifiantValeur voie(IdentifiantEtablissement etablissement);

    /** Une adhésion de cet établissement. */
    protected abstract IdentifiantValeur adhesion(IdentifiantEtablissement etablissement);

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.contrat", etablissement, Set.of(), Set.of());
    }

    private AdministrationDeMedicament administration(IdentifiantEtablissement ici, IdentifiantUsager usager,
                                                      UUID medicament, AdministrationDeMedicament.Geste geste,
                                                      UUID realise, AddendumDeCorrection addendum) {
        return new AdministrationDeMedicament(UUID.randomUUID(),
                new AdministrationDeMedicament.Visee(usager, ici, medicament), geste,
                new AdministrationDeMedicament.Consignation("inf.annie", LE), Optional.ofNullable(realise),
                Optional.ofNullable(addendum));
    }

    private static AdministrationDeMedicament.Geste prevue(IdentifiantValeur voie) {
        return new AdministrationDeMedicament.Geste(IssueDAdministration.PREVUE, Optional.of(LE.minusSeconds(3600)),
                Optional.empty(), Optional.of("1 comprimé"), voie, Optional.empty());
    }

    private static AdministrationDeMedicament.Geste donnee(IdentifiantValeur voie) {
        return new AdministrationDeMedicament.Geste(IssueDAdministration.DONNEE, Optional.of(LE.minusSeconds(3600)),
                Optional.of(LE.minusSeconds(3000)), Optional.of("1 comprimé"), voie, Optional.empty());
    }

    private static AdministrationDeMedicament.Geste nonDonnee(IdentifiantValeur voie) {
        return new AdministrationDeMedicament.Geste(IssueDAdministration.NON_DONNEE, Optional.empty(),
                Optional.empty(), Optional.empty(), voie, Optional.of("Refus : nausées"));
    }

    private ObservationDeLaMedication observation(IdentifiantEtablissement ici, IdentifiantUsager usager,
                                                  Optional<UUID> medicament, AddendumDeCorrection addendum) {
        return new ObservationDeLaMedication(UUID.randomUUID(), new ObservationDeLaMedication.Sujet(usager, ici,
                medicament), new ObservationDeLaMedication.Constat(LE.minusSeconds(600), adhesion(ici),
                Optional.of("Somnolence"), Optional.of("Urticaire"), Optional.of("Appel au médecin")),
                new ObservationDeLaMedication.Suites(Optional.of(UUID.randomUUID()), Optional.of(UUID.randomUUID())),
                new ObservationDeLaMedication.Consignation("inf.annie", LE), Optional.ofNullable(addendum));
    }

    @Test
    @DisplayName("une administration se relit à l'identique : prévue, donnée qui la réalise, non donnée en addendum")
    void administrationsRelues() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantUsager usager = usager(ici);
        UUID medicament = medicament(ici, usager);
        IdentifiantValeur voie = voie(ici);
        AdministrationDeMedicament prevue = administration(ici, usager, medicament, prevue(voie), null, null);
        AdministrationDeMedicament donnee = administration(ici, usager, medicament, donnee(voie),
                prevue.identifiant(), null);
        AdministrationDeMedicament addendum = administration(ici, usager, medicament, nonDonnee(voie), null,
                new AddendumDeCorrection(donnee.identifiant(), "Consignée donnée par erreur"));

        administrations().consigner(prevue);
        administrations().consigner(donnee);
        administrations().consigner(addendum);

        assertThat(administrations().duDossier(dans(ici), usager)).containsExactlyInAnyOrder(prevue, donnee,
                addendum);
    }

    @Test
    @DisplayName("une prise prévue ne se documente qu'une fois; une administration ne se corrige qu'une fois")
    void liensUniques() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantUsager usager = usager(ici);
        UUID medicament = medicament(ici, usager);
        IdentifiantValeur voie = voie(ici);
        AdministrationDeMedicament prevue = administration(ici, usager, medicament, prevue(voie), null, null);
        administrations().consigner(prevue);
        AdministrationDeMedicament donnee = administration(ici, usager, medicament, donnee(voie),
                prevue.identifiant(), null);
        administrations().consigner(donnee);
        administrations().consigner(administration(ici, usager, medicament, donnee(voie), null,
                new AddendumDeCorrection(donnee.identifiant(), "Dose")));
        String message = "Cette prise est déjà documentée, ou cette administration déjà corrigée : relisez le dossier.";

        assertThatThrownBy(() -> administrations().consigner(administration(ici, usager, medicament, donnee(voie),
                prevue.identifiant(), null))).isInstanceOf(RegleMetierViolee.class).hasMessage(message);
        assertThatThrownBy(() -> administrations().consigner(administration(ici, usager, medicament, donnee(voie),
                null, new AddendumDeCorrection(donnee.identifiant(), "Encore"))))
                .isInstanceOf(RegleMetierViolee.class).hasMessage(message);
        assertThat(administrations().duDossier(dans(ici), usager)).hasSize(3);
    }

    @Test
    @DisplayName("une observation se relit à l'identique, médicament et addendum compris ou absents")
    void observationsRelues() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantUsager usager = usager(ici);
        ObservationDeLaMedication generale = new ObservationDeLaMedication(UUID.randomUUID(),
                new ObservationDeLaMedication.Sujet(usager, ici, Optional.empty()),
                new ObservationDeLaMedication.Constat(LE, adhesion(ici), Optional.empty(), Optional.empty(),
                        Optional.empty()), ObservationDeLaMedication.Suites.AUCUNE,
                new ObservationDeLaMedication.Consignation("inf.annie", LE), Optional.empty());
        ObservationDeLaMedication complete = observation(ici, usager, Optional.of(medicament(ici, usager)),
                new AddendumDeCorrection(generale.identifiant(), "Adhésion mal saisie"));

        observations().consigner(generale);
        observations().consigner(complete);

        assertThat(observations().duDossier(dans(ici), usager)).containsExactlyInAnyOrder(generale, complete);
        assertThatThrownBy(() -> observations().consigner(observation(ici, usager, Optional.empty(),
                new AddendumDeCorrection(generale.identifiant(), "Encore")))).isInstanceOf(RegleMetierViolee.class)
                .hasMessage("Ce suivi est déjà corrigé : corrigez l'addendum le plus récent.");
    }

    @Test
    @DisplayName("on ne lit que l'usager visé, dans l'établissement du contexte")
    void cloisonne() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantEtablissement ailleurs = etablissement();
        IdentifiantUsager usager = usager(ici);
        IdentifiantUsager autre = usager(ici);
        administrations().consigner(administration(ici, usager, medicament(ici, usager), prevue(voie(ici)), null,
                null));
        observations().consigner(observation(ici, usager, Optional.empty(), null));

        assertThat(administrations().duDossier(dans(ici), autre)).isEmpty();
        assertThat(administrations().duDossier(dans(ailleurs), usager)).isEmpty();
        assertThat(observations().duDossier(dans(ici), autre)).isEmpty();
        assertThat(observations().duDossier(dans(ailleurs), usager)).isEmpty();
    }
}
