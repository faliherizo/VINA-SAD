package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Identifiants et clés composites des entités JPA du lot h-9 (US-609-h9, ADR-0229) : l'identifiant que Spring Data
 * voit est celui de la clé primaire; une clé composite vaut par ses seules composantes. La relecture, les factories et
 * les refus d'unicité eux-mêmes sont éprouvés par les suites de contrat sur les deux SGBD.
 */
@DisplayName("Entités JPA des interfaces et des échanges : identifiant, clés composites")
class EntitesDesInterfacesEtEchangesJpaTest {

    private static final UUID UN = UUID.randomUUID();
    private static final UUID DEUX = UUID.randomUUID();

    private static <T> T avec(T ligne, String nom, Object valeur) throws ReflectiveOperationException {
        Field champ = ligne.getClass().getDeclaredField(nom);
        champ.setAccessible(true);
        champ.set(ligne, valeur);
        return ligne;
    }

    @Test
    @DisplayName("chaque entité à identifiant simple rend, comme identifiant, la valeur de sa clé primaire")
    void identifiantDeLaClePrimaire() throws ReflectiveOperationException {
        assertThat(avec(new ChangementDeSituationJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new DecisionSurChangementJpa(), "changement", UN).getId()).isEqualTo(UN);
        assertThat(avec(new AnnulationDeChangementJpa(), "changement", UN).getId()).isEqualTo(UN);
        assertThat(avec(new PriseEnActeDAnnulationJpa(), "changement", UN).getId()).isEqualTo(UN);
        assertThat(avec(new DoublonDUsagersJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new DecisionSurFaitICLSCJpa(), "fait", UN).getId()).isEqualTo(UN);
        assertThat(avec(new ParticipationAUnFilJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new MessageDEchangeJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new PieceDEchangeJpa(), "identifiant", UN).getId()).isEqualTo(UN);
        assertThat(avec(new ReactionAUnEchangeJpa(), "identifiant", UN).getId()).isEqualTo(UN);
    }

    @Test
    @DisplayName("une entité à clé composite rend, comme identifiant, sa clé faite de ses composantes")
    void identifiantComposite() throws ReflectiveOperationException {
        assertThat(avec(avec(new LivraisonDeNotificationJpa(), "envoi", UN), "numero", 2).getId())
                .isEqualTo(new LivraisonDeNotificationJpa.Cle(UN, 2));
        assertThat(avec(avec(new VersionDeMessageDEchangeJpa(), "message", UN), "numero", 2).getId())
                .isEqualTo(new VersionDeMessageDEchangeJpa.Cle(UN, 2));
        assertThat(avec(avec(new DecisionSurDoublonJpa(), "doublon", UN), "rang", 2).getId())
                .isEqualTo(new DecisionSurDoublonJpa.Cle(UN, 2));
        assertThat(avec(avec(new FormatImportRsipaJpa(), "etablissement", "T-1"), "version", 2).getId())
                .isEqualTo(new FormatImportRsipaJpa.Cle("T-1", 2));
        assertThat(avec(avec(new NoteVerseeAuDciJpa(), "etablissement", "T-1"), "note", UN).getId())
                .isEqualTo(new NoteVerseeAuDciJpa.Cle("T-1", UN));
    }

    @Test
    @DisplayName("les clés à identifiant et numéro valent par leurs deux composantes")
    void clesNumerotees() {
        assertThat(new LivraisonDeNotificationJpa.Cle(UN, 1)).isEqualTo(new LivraisonDeNotificationJpa.Cle(UN, 1))
                .hasSameHashCodeAs(new LivraisonDeNotificationJpa.Cle(UN, 1))
                .isNotEqualTo(new LivraisonDeNotificationJpa.Cle(DEUX, 1))
                .isNotEqualTo(new LivraisonDeNotificationJpa.Cle(UN, 2))
                .isNotEqualTo(new LivraisonDeNotificationJpa.Cle()).isNotEqualTo(UN);
        assertThat(new VersionDeMessageDEchangeJpa.Cle(UN, 1)).isEqualTo(new VersionDeMessageDEchangeJpa.Cle(UN, 1))
                .hasSameHashCodeAs(new VersionDeMessageDEchangeJpa.Cle(UN, 1))
                .isNotEqualTo(new VersionDeMessageDEchangeJpa.Cle(DEUX, 1))
                .isNotEqualTo(new VersionDeMessageDEchangeJpa.Cle(UN, 2))
                .isNotEqualTo(new VersionDeMessageDEchangeJpa.Cle()).isNotEqualTo(UN);
        assertThat(new DecisionSurDoublonJpa.Cle(UN, 1)).isEqualTo(new DecisionSurDoublonJpa.Cle(UN, 1))
                .hasSameHashCodeAs(new DecisionSurDoublonJpa.Cle(UN, 1))
                .isNotEqualTo(new DecisionSurDoublonJpa.Cle(DEUX, 1))
                .isNotEqualTo(new DecisionSurDoublonJpa.Cle(UN, 2))
                .isNotEqualTo(new DecisionSurDoublonJpa.Cle()).isNotEqualTo(UN);
        assertThat(new FormatImportRsipaJpa.Cle("T-1", 1)).isEqualTo(new FormatImportRsipaJpa.Cle("T-1", 1))
                .hasSameHashCodeAs(new FormatImportRsipaJpa.Cle("T-1", 1))
                .isNotEqualTo(new FormatImportRsipaJpa.Cle("T-2", 1))
                .isNotEqualTo(new FormatImportRsipaJpa.Cle("T-1", 2))
                .isNotEqualTo(new FormatImportRsipaJpa.Cle()).isNotEqualTo(UN);
    }

    @Test
    @DisplayName("les clés à deux identifiants, ou à un établissement et un identifiant, valent par les deux")
    void clesDoubles() {
        assertThat(new NoteVerseeAuDciJpa.Cle("T-1", UN)).isEqualTo(new NoteVerseeAuDciJpa.Cle("T-1", UN))
                .hasSameHashCodeAs(new NoteVerseeAuDciJpa.Cle("T-1", UN))
                .isNotEqualTo(new NoteVerseeAuDciJpa.Cle("T-2", UN))
                .isNotEqualTo(new NoteVerseeAuDciJpa.Cle("T-1", DEUX))
                .isNotEqualTo(new NoteVerseeAuDciJpa.Cle()).isNotEqualTo(UN);
        assertThat(new RecuARelireJpa.Cle("T-1", "ticket")).isEqualTo(new RecuARelireJpa.Cle("T-1", "ticket"))
                .hasSameHashCodeAs(new RecuARelireJpa.Cle("T-1", "ticket"))
                .isNotEqualTo(new RecuARelireJpa.Cle("T-2", "ticket"))
                .isNotEqualTo(new RecuARelireJpa.Cle("T-1", "autre"))
                .isNotEqualTo(new RecuARelireJpa.Cle()).isNotEqualTo(UN);
        assertThat(new JetonDAppareilJpa.Cle("T-1", "jeton")).isEqualTo(new JetonDAppareilJpa.Cle("T-1", "jeton"))
                .hasSameHashCodeAs(new JetonDAppareilJpa.Cle("T-1", "jeton"))
                .isNotEqualTo(new JetonDAppareilJpa.Cle("T-2", "jeton"))
                .isNotEqualTo(new JetonDAppareilJpa.Cle("T-1", "autre"))
                .isNotEqualTo(new JetonDAppareilJpa.Cle()).isNotEqualTo(UN);
        assertThat(new LienAppelOccurrenceJpa.Cle(UN, DEUX)).isEqualTo(new LienAppelOccurrenceJpa.Cle(UN, DEUX))
                .hasSameHashCodeAs(new LienAppelOccurrenceJpa.Cle(UN, DEUX))
                .isNotEqualTo(new LienAppelOccurrenceJpa.Cle(DEUX, DEUX))
                .isNotEqualTo(new LienAppelOccurrenceJpa.Cle(UN, UN))
                .isNotEqualTo(new LienAppelOccurrenceJpa.Cle()).isNotEqualTo(UN);
        assertThat(new InviteAUnAppelDeFilJpa.Cle(UN, "inf.a")).isEqualTo(new InviteAUnAppelDeFilJpa.Cle(UN, "inf.a"))
                .hasSameHashCodeAs(new InviteAUnAppelDeFilJpa.Cle(UN, "inf.a"))
                .isNotEqualTo(new InviteAUnAppelDeFilJpa.Cle(DEUX, "inf.a"))
                .isNotEqualTo(new InviteAUnAppelDeFilJpa.Cle(UN, "inf.b"))
                .isNotEqualTo(new InviteAUnAppelDeFilJpa.Cle()).isNotEqualTo(UN);
        assertThat(new AccuseDeMessageDEchangeJpa.Cle(UN, "inf.a", true))
                .isEqualTo(new AccuseDeMessageDEchangeJpa.Cle(UN, "inf.a", true))
                .hasSameHashCodeAs(new AccuseDeMessageDEchangeJpa.Cle(UN, "inf.a", true))
                .isNotEqualTo(new AccuseDeMessageDEchangeJpa.Cle(DEUX, "inf.a", true))
                .isNotEqualTo(new AccuseDeMessageDEchangeJpa.Cle(UN, "inf.b", true))
                .isNotEqualTo(new AccuseDeMessageDEchangeJpa.Cle(UN, "inf.a", false))
                .isNotEqualTo(new AccuseDeMessageDEchangeJpa.Cle()).isNotEqualTo(UN);
    }
}
