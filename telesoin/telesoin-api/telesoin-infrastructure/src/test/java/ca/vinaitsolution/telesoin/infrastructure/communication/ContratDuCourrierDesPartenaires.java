package ca.vinaitsolution.telesoin.infrastructure.communication;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.CourrierDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.InvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link CourrierDesPartenaires} (critère 8.6, ADR-0059, US-651), joué contre le relais d'essai et
 * contre Mailpit : l'invitation au portail arrive au courriel de la fiche, sans rien de l'avis qui l'a causée; un
 * transport en panne rend faux, sans lever, pour que la série se poursuive.
 */
public abstract class ContratDuCourrierDesPartenaires {

    protected static final String DESTINATAIRE = "accueil@eesad.demonstration.invalid";
    private static final UUID ORIENTATION = UUID.fromString("6f1c2b8a-3d4e-4f5a-9b6c-7d8e9f0a1b2c");

    /** Le courrier, son transport configuré. */
    protected abstract CourrierDesPartenaires courrier();

    /** Le même courrier, sans adresse d'expédition. */
    protected abstract CourrierDesPartenaires courrierNonConfigure();

    /** Fait tomber le transport en panne. */
    protected abstract void tomberEnPanne();

    /** Ce que le transport a reçu : sujet, saut de ligne, texte. */
    protected abstract List<String> remis();

    /** À qui le transport a remis, dans l'ordre. */
    protected abstract List<String> destinataires();

    private static InvitationAuPortail invitation() {
        return new InvitationAuPortail(UUID.randomUUID(), IdentifiantEtablissement.capitaleNationale(),
                UUID.randomUUID(), DESTINATAIRE, Set.of(new InvitationAuPortail.CleDAvis(NatureDAvis.NOUVELLE_DEMANDE,
                ORIENTATION, Instant.parse("2027-03-10T15:00:00Z"))), Instant.parse("2027-03-10T16:00:00Z"), false);
    }

    @Test
    @DisplayName("contrat : disponible seulement avec son transport et son adresse d'expédition")
    void disponibilite() {
        assertThat(courrier().estDisponible()).isTrue();
        assertThat(courrierNonConfigure().estDisponible()).isFalse();
    }

    @Test
    @DisplayName("contrat : l'invitation arrive au courriel de la fiche, sans référence à l'avis")
    void invitationRemise() {
        assertThat(courrier().inviter(invitation())).isTrue();

        assertThat(destinataires()).containsExactly(DESTINATAIRE);
        assertThat(remis()).singleElement().satisfies(texte -> assertThat(texte).contains(InvitationAuPortail.MESSAGE)
                .doesNotContain(ORIENTATION.toString()).doesNotContain("demande"));
    }

    @Test
    @DisplayName("contrat : un transport en panne rend faux, sans lever")
    void panne() {
        tomberEnPanne();

        assertThat(courrier().inviter(invitation())).isFalse();
        assertThat(remis()).isEmpty();
    }
}
