package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.EtatDeLInvite;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.NatureDeSituation;
import ca.vinaitsolution.telesoin.domain.notification.RecuARelire;
import ca.vinaitsolution.telesoin.domain.notification.RecuAttendu;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.ChampRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EcritureDesDatesRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EncodageRsipa;
import ca.vinaitsolution.telesoin.domain.usager.FormatDImportRsipa;
import ca.vinaitsolution.telesoin.domain.usager.SeparateurRsipa;
import java.lang.reflect.Modifier;
import java.sql.SQLException;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Décisions des dépôts JPA du lot h-9 (US-609-h9, ADR-0229) que les SGBD ne provoquent pas à la demande : la branche
 * « un geste simultané vient d'inscrire la ligne » des écritures idempotentes (l'insertion compte zéro : on remplace),
 * la ligne déjà connue qui n'est pas réinsérée, le refus de la base autre qu'un doublon qui remonte tel quel, et un
 * changement dont le message cité n'est plus lisible. Les chemins ordinaires sont éprouvés par les suites de contrat
 * sur les deux SGBD.
 */
@DisplayName("Écritures idempotentes des interfaces et des échanges : décisions hors d'atteinte des SGBD")
class EcrituresIdempotentesDesInterfacesEtEchangesTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("T-1");
    private static final Instant LE = Instant.parse("2026-11-24T17:00:00Z");

    private static <R> R depot(Class<R> type) {
        return mock(type, withSettings().defaultAnswer(Answers.CALLS_REAL_METHODS));
    }

    private static AppelDeFil.Invite invite() {
        return new AppelDeFil.Invite("inf.b", EtatDeLInvite.INVITE, Optional.empty(), Optional.empty());
    }

    @Test
    @DisplayName("invité : connu, il est remplacé sans insertion; inscrit entre-temps par un geste simultané, aussi")
    void inviteRemplace() {
        UUID appel = UUID.randomUUID();
        InvitesAUnAppelDeFilRepository connu = depot(InvitesAUnAppelDeFilRepository.class);
        doReturn(true).when(connu).existsById(any());
        doReturn(1).when(connu).remplacer(appel, invite());
        connu.ranger(appel, ICI, invite());
        verify(connu, never()).inserer(any(), any(), any());
        verify(connu).remplacer(appel, invite());

        InvitesAUnAppelDeFilRepository course = depot(InvitesAUnAppelDeFilRepository.class);
        doReturn(false).when(course).existsById(any());
        doReturn(0).when(course).inserer(appel, "T-1", invite());
        doReturn(1).when(course).remplacer(appel, invite());
        course.ranger(appel, ICI, invite());
        verify(course).remplacer(appel, invite());
    }

    @Test
    @DisplayName("reçu, fil et archivage déjà connus : rien n'est réinséré, zéro ligne ajoutée")
    void dejaConnus() {
        RecuARelire recu = new RecuARelire(UUID.randomUUID(), ICI, new RecuAttendu("ticket", "ExponentPushToken[a]"),
                LE);
        RecusARelireRepository recus = depot(RecusARelireRepository.class);
        doReturn(true).when(recus).existsById(new RecuARelireJpa.Cle("T-1", "ticket"));
        assertThat(recus.inscrire(recu)).isZero();
        verify(recus, never()).inserer(any());

        Fil fil = Fil.transverse(new Fil.Creation(ICI, "inf.a", LE, UUID::randomUUID), "Garde");
        FilsDEchangeRepository fils = depot(FilsDEchangeRepository.class);
        doReturn(true).when(fils).existsById(fil.identifiant());
        assertThat(fils.creer(fil)).isZero();
        verify(fils, never()).inserer(any(), any());

        ArchivagesDeFilsRepository archivages = depot(ArchivagesDeFilsRepository.class);
        doReturn(true).when(archivages).existsById(fil.identifiant());
        assertThat(archivages.archiver(fil, "inf.a")).isZero();
        verify(archivages, never()).inserer(any(), any());
    }

    private static FormatDImportRsipa format() {
        Map<ChampRsipa, String> colonnes = new EnumMap<>(ChampRsipa.class);
        colonnes.put(ChampRsipa.IDENTIFIANT_SOURCE, "No usager");
        colonnes.put(ChampRsipa.DATE_EVALUATION, "Date OEMC");
        colonnes.put(ChampRsipa.PROFIL_ISO_SMAF, "Profil");
        return new FormatDImportRsipa(1, new FormatDImportRsipa.Structure(EncodageRsipa.UTF_8,
                SeparateurRsipa.POINT_VIRGULE, EcritureDesDatesRsipa.AAAA_MM_JJ, "RSIPA"), colonnes,
                Optional.of(new FormatDImportRsipa.Declaration("Export", "pil.h9", LE)));
    }

    @Test
    @DisplayName("format : un refus de la base autre qu'un doublon de version remonte tel quel, sans refus métier")
    void formatRefusAutreQueDoublon() {
        FormatsImportRsipaRepository formats = mock(FormatsImportRsipaRepository.class);
        DataIntegrityViolationException verification =
                new DataIntegrityViolationException("vérification", new SQLException("refusée", "23514"));
        when(formats.saveAndFlush(any())).thenThrow(verification);
        ContexteAutorisation contexte = new ContexteAutorisation("pil.h9", ICI, Set.of(), Set.of());

        assertThatThrownBy(() -> new DepotFormatsRsipaJpa(formats).declarer(contexte, format()))
                .isSameAs(verification);
    }

    @Test
    @DisplayName("changement dont le message cité n'est plus lisible : relu sans événement")
    void changementSansMessageLisible() {
        ChangementDeSituation signale = new ChangementDeSituation(UUID.randomUUID(), ICI,
                new IdentifiantUsager(UUID.randomUUID()), NatureDeSituation.HOSPITALISATION, LE,
                new ChangementDeSituation.Signalement(UUID.randomUUID(), "DCI", LE, "A01", "V-1"), Optional.empty());

        ChangementDeSituation relu = ChangementDeSituationJpa.de(signale).versDomaine(null, Optional.empty(),
                Optional.empty());

        assertThat(relu.signalement().evenement()).isEmpty();
        assertThat(relu.signalement().sejour()).isEqualTo("V-1");
        assertThat(relu.identifiant()).isEqualTo(signale.identifiant());
    }

    @Test
    @DisplayName("les vues lues seulement en jointure gardent le constructeur protégé sans argument que JPA exige")
    void vuesDeJointureInstanciables() throws ReflectiveOperationException {
        for (Class<?> vue : new Class<?>[] {ArchivageDeFilDEchangeJpa.class, FinDeParticipationAUnFilJpa.class,
                MessageDInterfaceCiteJpa.class}) {
            assertThat(Modifier.isProtected(vue.getDeclaredConstructor().getModifiers())).as(vue.getSimpleName())
                    .isTrue();
            assertThat(vue.getDeclaredConstructor().newInstance()).isInstanceOf(vue);
        }
    }
}
