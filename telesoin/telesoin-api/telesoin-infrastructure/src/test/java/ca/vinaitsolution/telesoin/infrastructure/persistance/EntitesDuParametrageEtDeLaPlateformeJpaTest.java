package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.SurchargeDeLibelle;
import ca.vinaitsolution.telesoin.domain.organisation.CibleDeSurcharge;
import ca.vinaitsolution.telesoin.domain.organisation.SurchargeDeParametre;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDeMoteurIa;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ContenuDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.ElementDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.JourFerie;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.PublicDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriqueDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.TraceDeSaisie;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeReglages;
import ca.vinaitsolution.telesoin.domain.tenant.ContactDEtablissement;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

/**
 * Identifiants, clés composites et décisions locales des adaptateurs JPA du lot h-8 (paramétrage de l'établissement et
 * plateforme; US-609-h8, ADR-0229), que les SGBD n'éprouvent pas : l'identifiant que Spring Data voit est celui de la
 * clé primaire; une clé composite vaut par ses seules composantes; un refus de la base qui n'est pas une unicité reste
 * une erreur; les rôles d'un acte se relisent sans entrée vide; la liste des jours fériés n'est relue qu'à l'échéance de
 * sa validité. L'écriture et la relecture elles-mêmes sont éprouvées par les suites de contrat sur les deux SGBD.
 */
@DisplayName("Entités et adaptateurs JPA du paramétrage et de la plateforme : identifiants, clés, décisions locales")
class EntitesDuParametrageEtDeLaPlateformeJpaTest {

    private static final UUID UN = UUID.randomUUID();
    private static final UUID DEUX = UUID.randomUUID();
    private static final Instant LE = Instant.parse("2026-12-13T15:00:00Z");
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("H8-ICI");

    @Test
    @DisplayName("chaque entité rend, comme identifiant, la valeur de sa clé primaire")
    void identifiantDeLaClePrimaire() {
        assertThat(ChoixDeMoteurIaJpa.de(ICI, new ChoixDeMoteurIa("guide", "guide-local", LocalDate.of(2027, 1, 4),
                "Motif", new TraceDeSaisie("admin", LE))).getId())
                .isEqualTo(new ChoixDeMoteurIaJpa.Cle("H8-ICI", "guide", LE));
        assertThat(ContactDEtablissementJpa.de(ICI, 2, new ContactDEtablissement("Soutien", "Équipe TI",
                "ti@exemple.qc.ca", null)).getId()).isEqualTo(new ContactDEtablissementJpa.Cle("H8-ICI", 2));
        assertThat(ElementDeNoteDeVersionJpa.de(UN, 3, new ElementDeNote(RubriqueDeNote.NOUVEAUTE,
                PublicDeLaNote.UTILISATEURS, "Texte", null)).getId()).isEqualTo(new ElementDeNoteDeVersionJpa.Cle(UN, 3));
        assertThat(EtatDeCycleDeVieJpa.de(UN, 0, new EtatDuCycle("A_FAIRE", "À faire", "A_FAIRE")).getId())
                .isEqualTo(new RangDansLaVersionDuCycle(UN, 0));
        assertThat(TransitionDeCycleDeVieJpa.de(UN, 1, new TransitionDuCycle("VALIDER", "Valider", "A_FAIRE", "FAITE",
                "dossier-sante.dossier.consigner", false)).getId()).isEqualTo(new RangDansLaVersionDuCycle(UN, 1));
        assertThat(JourFerieJpa.de(new JourFerie(LocalDate.of(2027, 6, 24), "Fête nationale", null,
                new JourFerie.Inscription("exploitant", LE))).getId()).isEqualTo(LocalDate.of(2027, 6, 24));
        assertThat(SurchargeDeLibelleJpa.de(UN, ICI, new SurchargeDeLibelle(new CleDeLibelle("accueil.titre"),
                new LangueDeLibelle("fr"), Optional.empty(), "admin", LE)).getId()).isEqualTo(UN);
        CleDeModule module = new CleDeModule("agenda");
        assertThat(SurchargeDeParametreJpa.de(ICI, new SurchargeDeParametre(new CibleDeSurcharge("UNITE", "U-1"), module,
                "delai", Optional.empty(), LocalDate.of(2027, 1, 4), "admin", LE)).getId())
                .isEqualTo(new SurchargeDeParametreJpa.Cle("H8-ICI", "agenda", "UNITE", "U-1", "delai", LE));
        assertThat(VersionDeReglagesJpa.de(ICI, new VersionDeReglages(module, 2, new TreeMap<>(),
                new SignatureDeVersion("admin", LE)), new JsonFige()).getId())
                .isEqualTo(new VersionDeReglagesJpa.Cle("H8-ICI", "agenda", 2));
    }

    @Test
    @DisplayName("une clé composite vaut par ses composantes, toutes et rien qu'elles")
    void clesComposites() {
        assertThat(new ChoixDeMoteurIaJpa.Cle("ICI", "guide", LE)).isEqualTo(new ChoixDeMoteurIaJpa.Cle("ICI", "guide", LE))
                .hasSameHashCodeAs(new ChoixDeMoteurIaJpa.Cle("ICI", "guide", LE))
                .isNotEqualTo(new ChoixDeMoteurIaJpa.Cle("AILLEURS", "guide", LE))
                .isNotEqualTo(new ChoixDeMoteurIaJpa.Cle("ICI", "assistant", LE))
                .isNotEqualTo(new ChoixDeMoteurIaJpa.Cle("ICI", "guide", LE.plusSeconds(1))).isNotEqualTo("ICI");
        assertThat(new ChoixDeMoteurIaJpa.Cle()).isEqualTo(new ChoixDeMoteurIaJpa.Cle());

        assertThat(new ContactDEtablissementJpa.Cle("ICI", 1)).isEqualTo(new ContactDEtablissementJpa.Cle("ICI", 1))
                .hasSameHashCodeAs(new ContactDEtablissementJpa.Cle("ICI", 1))
                .isNotEqualTo(new ContactDEtablissementJpa.Cle("AILLEURS", 1))
                .isNotEqualTo(new ContactDEtablissementJpa.Cle("ICI", 2)).isNotEqualTo("ICI");
        assertThat(new ContactDEtablissementJpa.Cle()).isEqualTo(new ContactDEtablissementJpa.Cle());

        assertThat(new ElementDeNoteDeVersionJpa.Cle(UN, 1)).isEqualTo(new ElementDeNoteDeVersionJpa.Cle(UN, 1))
                .hasSameHashCodeAs(new ElementDeNoteDeVersionJpa.Cle(UN, 1))
                .isNotEqualTo(new ElementDeNoteDeVersionJpa.Cle(DEUX, 1))
                .isNotEqualTo(new ElementDeNoteDeVersionJpa.Cle(UN, 2)).isNotEqualTo(UN);
        assertThat(new ElementDeNoteDeVersionJpa.Cle()).isEqualTo(new ElementDeNoteDeVersionJpa.Cle());

        assertThat(new RangDansLaVersionDuCycle(UN, 0)).isEqualTo(new RangDansLaVersionDuCycle(UN, 0))
                .hasSameHashCodeAs(new RangDansLaVersionDuCycle(UN, 0))
                .isNotEqualTo(new RangDansLaVersionDuCycle(DEUX, 0))
                .isNotEqualTo(new RangDansLaVersionDuCycle(UN, 1)).isNotEqualTo(UN);
        assertThat(new RangDansLaVersionDuCycle()).isEqualTo(new RangDansLaVersionDuCycle());

        assertThat(new VersionDeReglagesJpa.Cle("ICI", "agenda", 1))
                .isEqualTo(new VersionDeReglagesJpa.Cle("ICI", "agenda", 1))
                .hasSameHashCodeAs(new VersionDeReglagesJpa.Cle("ICI", "agenda", 1))
                .isNotEqualTo(new VersionDeReglagesJpa.Cle("AILLEURS", "agenda", 1))
                .isNotEqualTo(new VersionDeReglagesJpa.Cle("ICI", "routes", 1))
                .isNotEqualTo(new VersionDeReglagesJpa.Cle("ICI", "agenda", 2)).isNotEqualTo("ICI");
        assertThat(new VersionDeReglagesJpa.Cle()).isEqualTo(new VersionDeReglagesJpa.Cle());

        SurchargeDeParametreJpa.Cle surcharge = new SurchargeDeParametreJpa.Cle("ICI", "agenda", "UNITE", "U-1", "delai",
                LE);
        assertThat(surcharge).isEqualTo(new SurchargeDeParametreJpa.Cle("ICI", "agenda", "UNITE", "U-1", "delai", LE))
                .hasSameHashCodeAs(new SurchargeDeParametreJpa.Cle("ICI", "agenda", "UNITE", "U-1", "delai", LE))
                .isNotEqualTo(new SurchargeDeParametreJpa.Cle("AILLEURS", "agenda", "UNITE", "U-1", "delai", LE))
                .isNotEqualTo(new SurchargeDeParametreJpa.Cle("ICI", "routes", "UNITE", "U-1", "delai", LE))
                .isNotEqualTo(new SurchargeDeParametreJpa.Cle("ICI", "agenda", "TERRITOIRE", "U-1", "delai", LE))
                .isNotEqualTo(new SurchargeDeParametreJpa.Cle("ICI", "agenda", "UNITE", "U-2", "delai", LE))
                .isNotEqualTo(new SurchargeDeParametreJpa.Cle("ICI", "agenda", "UNITE", "U-1", "seuil", LE))
                .isNotEqualTo(new SurchargeDeParametreJpa.Cle("ICI", "agenda", "UNITE", "U-1", "delai",
                        LE.plusSeconds(1)))
                .isNotEqualTo("ICI");
        assertThat(new SurchargeDeParametreJpa.Cle()).isEqualTo(new SurchargeDeParametreJpa.Cle());
    }

    @Test
    @DisplayName("note de version : un refus de la base qui n'est pas une unicité reste une erreur, non un refus métier")
    void refusQuiNEstPasUneUnicite() {
        NotesDeVersionRepository notes = mock(NotesDeVersionRepository.class);
        ElementsDeNotesDeVersionRepository elements = mock(ElementsDeNotesDeVersionRepository.class);
        DataIntegrityViolationException verification = new DataIntegrityViolationException("vérification",
                new SQLException("ck_note_de_version_dates", "23514"));
        when(notes.findById(any())).thenReturn(Optional.empty());
        when(notes.saveAndFlush(any())).thenThrow(verification);
        NoteDeVersion note = NoteDeVersion.rediger(UN, new ContenuDeLaNote("9.9", "Titre", LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 1, 8), List.of()), new NoteDeVersion.Signature("exploitation", LE));

        assertThatThrownBy(() -> new DepotNotesDeVersionJpa(notes, elements).enregistrer(note)).isSameAs(verification);
    }

    @Test
    @DisplayName("journal de l'exploitation : les rôles se relisent sans entrée vide ni espace")
    void rolesSansEntreeVide() {
        ActesDeLExploitationRepository actes = mock(ActesDeLExploitationRepository.class);
        ActesDeLExploitationRepository.ActeLu lu = new ActesDeLExploitationRepository.ActeLu(UN, "H8-ICI", "exploitant",
                "ROLE_TS_SUPER_ADMIN, ,ROLE_TS_ADMINISTRATION,", ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT, LE, 5,
                true, "H8-EXPLOITATION");
        when(actes.actes(any(), any(), anyString(), any())).thenReturn(new PageImpl<>(List.of(lu),
                PageRequest.of(0, 10), 1));

        List<EntreeJournal> entrees = new JournalDeLExploitationJpa(actes).actesSurLesEtablissements(
                new FenetreTemporelle(LE.minusSeconds(60), LE), Optional.of(ICI), new Pagination(0, 10)).elements();

        assertThat(entrees).singleElement().satisfies(entree -> assertThat(entree.rolesDeLAuteur())
                .containsExactlyInAnyOrder(Role.ROLE_TS_SUPER_ADMIN, Role.ROLE_TS_ADMINISTRATION));
    }

    @Test
    @DisplayName("jours fériés : la liste relevée sert jusqu'à l'échéance de sa validité, puis est relue")
    void releveDesJoursFeries() {
        JoursFeriesRepository jours = mock(JoursFeriesRepository.class);
        LocalDate fete = LocalDate.of(2027, 6, 24);
        when(jours.jours()).thenReturn(List.of(fete));
        Instant[] maintenant = {LE};
        Clock horloge = mock(Clock.class);
        when(horloge.instant()).thenAnswer(appel -> maintenant[0]);
        when(horloge.getZone()).thenReturn(ZoneOffset.UTC);
        JoursFeriesJpa joursFeries = new JoursFeriesJpa(jours, horloge, Duration.ofMinutes(1));

        assertThat(joursFeries.dates()).containsExactly(fete);
        maintenant[0] = LE.plusSeconds(59);
        assertThat(joursFeries.dates()).containsExactly(fete);
        verify(jours, times(1)).jours();
        maintenant[0] = LE.plusSeconds(60);
        assertThat(joursFeries.dates()).containsExactly(fete);
        verify(jours, times(2)).jours();
    }
}
