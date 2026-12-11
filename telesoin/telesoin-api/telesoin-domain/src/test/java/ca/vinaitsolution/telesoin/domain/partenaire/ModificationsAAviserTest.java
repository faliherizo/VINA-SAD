package ca.vinaitsolution.telesoin.domain.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-617 — critère 8.6 du Devis (ADR-0218) : le partenaire est avisé des modifications de l'établissement sur ce qui
 * lui est confié, et seulement de celles qui le concernent.
 */
@DisplayName("Avis au partenaire des modifications (critère 8.6, US-617)")
class ModificationsAAviserTest {

    static final Instant MAINTENANT = Instant.parse("2027-03-01T12:00:00Z");
    static final UUID EESAD = new UUID(4, 1);
    static final UUID RPA = new UUID(4, 2);
    static final UUID MANDAT = new UUID(9, 1);

    @Test
    @DisplayName("une modification qui concerne le partenaire du fil s'avise pendant la fenêtre de rappel")
    void modificationDuPartenaire() {
        List<FilDesAvis.Avis> avis = new FilDesAvis(MAINTENANT)
                .modification(EESAD, new ModificationAAviser(NatureDAvis.PIECE_PARTAGEE, EESAD, MANDAT,
                        MAINTENANT.minusSeconds(60)))
                .modification(EESAD, new ModificationAAviser(NatureDAvis.DEPOT_REFUSE, EESAD, MANDAT,
                        MAINTENANT.minusSeconds(120)))
                .modification(EESAD, new ModificationAAviser(NatureDAvis.PLAN_PARTAGE_MODIFIE, EESAD, MANDAT,
                        MAINTENANT.minus(FilDesAvis.FENETRE).minusSeconds(1)))
                .avis();

        assertThat(avis).extracting(FilDesAvis.Avis::nature)
                .containsExactly(NatureDAvis.DEPOT_REFUSE, NatureDAvis.PIECE_PARTAGEE);
        assertThat(avis).allSatisfy(un -> assertThat(un.reference()).isEqualTo(MANDAT));
    }

    @Test
    @DisplayName("une modification d'un autre partenaire est refusée par le fil, jamais avisée")
    void modificationDUnAutrePartenaire() {
        FilDesAvis fil = new FilDesAvis(MAINTENANT);
        ModificationAAviser etrangere = new ModificationAAviser(NatureDAvis.SERVICE_DECLARE_CONTESTE, RPA, MANDAT,
                MAINTENANT);

        assertThatThrownBy(() -> fil.modification(EESAD, etrangere))
                .isInstanceOf(AvisEtrangerAuPartenaire.class)
                .hasMessageContaining("SERVICE_DECLARE_CONTESTE")
                .satisfies(refus -> assertThat(((AvisEtrangerAuPartenaire) refus).nature())
                        .isEqualTo(NatureDAvis.SERVICE_DECLARE_CONTESTE));
        assertThat(fil.avis()).isEmpty();
        assertThat(etrangere.concerne(RPA)).isTrue();
        assertThat(etrangere.concerne(EESAD)).isFalse();
    }

    @Test
    @DisplayName("une modification nomme sa nature, son partenaire, ce qu'elle désigne et son instant")
    void champsExiges() {
        assertThatThrownBy(() -> new ModificationAAviser(null, EESAD, MANDAT, MAINTENANT))
                .isInstanceOf(NullPointerException.class).hasMessage("nature");
        assertThatThrownBy(() -> new ModificationAAviser(NatureDAvis.PIECE_PARTAGEE, null, MANDAT, MAINTENANT))
                .isInstanceOf(NullPointerException.class).hasMessage("partenaire");
        assertThatThrownBy(() -> new ModificationAAviser(NatureDAvis.PIECE_PARTAGEE, EESAD, null, MAINTENANT))
                .isInstanceOf(NullPointerException.class).hasMessage("reference");
        assertThatThrownBy(() -> new ModificationAAviser(NatureDAvis.PIECE_PARTAGEE, EESAD, MANDAT, null))
                .isInstanceOf(NullPointerException.class).hasMessage("le");
    }

    @Test
    @DisplayName("un refus de dépôt ou une contestation attend un geste; les autres modifications se lisent")
    void actionsRequises() {
        assertThat(NatureDAvis.DEPOT_REFUSE.actionRequise()).isTrue();
        assertThat(NatureDAvis.SERVICE_DECLARE_CONTESTE.actionRequise()).isTrue();
        assertThat(List.of(NatureDAvis.PRIORITE_DE_LA_DEMANDE_MODIFIEE, NatureDAvis.ECHEANCE_DE_LA_DEMANDE_MODIFIEE,
                NatureDAvis.PIECE_PARTAGEE, NatureDAvis.PIECE_RETIREE_DU_PARTAGE, NatureDAvis.DEPOT_ACCEPTE,
                NatureDAvis.SERVICE_DECLARE_RECONNU, NatureDAvis.PLAN_PARTAGE_MODIFIE))
                .allSatisfy(nature -> assertThat(nature.actionRequise()).isFalse());
        assertThat(NatureDAvis.PLAN_PARTAGE_MODIFIE.libelle()).isEqualTo("Plan partagé modifié par l'établissement");
        assertThat(NatureDAvis.values()).allSatisfy(nature -> assertThat(nature.name().length())
                .as("la colonne invitation_au_portail_avis.nature tient 40 caractères").isLessThanOrEqualTo(40));
    }
}
