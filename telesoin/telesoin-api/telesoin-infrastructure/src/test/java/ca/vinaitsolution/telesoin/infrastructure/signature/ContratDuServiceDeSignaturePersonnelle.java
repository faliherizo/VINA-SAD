package ca.vinaitsolution.telesoin.infrastructure.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.signature.ActeDeSignatureEnConflit;
import ca.vinaitsolution.telesoin.domain.signature.DemandeDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle.Statut;
import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.PreuveDAuthentification;
import ca.vinaitsolution.telesoin.domain.signature.QualiteSurPlace;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SessionDeSignaturePersonnelle;
import ca.vinaitsolution.telesoin.domain.signature.SignataireAtteste;
import ca.vinaitsolution.telesoin.domain.signature.SignataireSurPlace;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link ServiceDeSignaturePersonnelle} (ADR-0126), éprouvé contre chaque implémentation : VinaSign
 * simulé et le vrai serveur VinaSign en conteneurs. Le signataire est joué comme le fait l'interface intégrée
 * (ouverture de la session, consentement, signature ou refus).
 */
public abstract class ContratDuServiceDeSignaturePersonnelle {

    /** L'implémentation éprouvée. */
    protected abstract ServiceDeSignaturePersonnelle service();

    /** Le signataire signe dans la session intégrée, comme l'iframe du fournisseur le ferait. */
    protected abstract void signer(SessionDeSignaturePersonnelle session);

    /** Le signataire refuse dans la session intégrée. */
    protected abstract void refuser(SessionDeSignaturePersonnelle session);

    protected static EmpreinteDuContenu empreinte() {
        return EmpreinteDuContenu.de("nature=note-d-intervention\nidentifiant=" + UUID.randomUUID() + "\n");
    }

    protected static DemandeDeSignaturePersonnelle demande(EmpreinteDuContenu empreinte) {
        return new DemandeDeSignaturePersonnelle(empreinte, UUID.randomUUID().toString(),
                new SignataireAtteste("inf.tremblay-" + UUID.randomUUID(), "Julie Tremblay",
                        new PreuveDAuthentification(Instant.now().minusSeconds(20), Set.of("pwd", "otp"))),
                NiveauDeSignature.RENFORCE, "fr");
    }

    /** L'usager, ou son représentant légal, signe sur place devant l'intervenante attestée (ADR-0209). */
    protected static DemandeDeSignaturePersonnelle demandeSurPlace(EmpreinteDuContenu empreinte, QualiteSurPlace qualite,
                                                                   Optional<String> represente) {
        return new DemandeDeSignaturePersonnelle(empreinte, UUID.randomUUID().toString(),
                new SignataireSurPlace("Julie Roy", qualite, represente, new SignataireAtteste(
                        "inf.tremblay-" + UUID.randomUUID(), "Julie Tremblay",
                        new PreuveDAuthentification(Instant.now().minusSeconds(20), Set.of("pwd")))),
                NiveauDeSignature.SIMPLE, "fr");
    }

    @Test
    @DisplayName("contrat — sur place (ADR-0209) : l'usager signe, et l'enveloppe porte le sceau de l'empreinte demandée")
    void signeeSurPlace() {
        EmpreinteDuContenu empreinte = empreinte();
        SessionDeSignaturePersonnelle session = service().ouvrir(demandeSurPlace(empreinte, QualiteSurPlace.USAGER,
                Optional.empty()));

        assertThat(service().issue(session.enveloppe(), empreinte).statut()).isEqualTo(Statut.EN_COURS);
        signer(session);

        IssueDeSignaturePersonnelle issue = service().issue(session.enveloppe(), empreinte);
        assertThat(issue.statut()).isEqualTo(Statut.SIGNEE);
        assertThat(issue.signature().orElseThrow().sceau().empreinte()).isEqualTo(empreinte);
    }

    @Test
    @DisplayName("contrat — sur place (ADR-0209) : le représentant légal signe au nom de l'usager, ou refuse")
    void representantSurPlace() {
        EmpreinteDuContenu empreinte = empreinte();
        SessionDeSignaturePersonnelle session = service().ouvrir(demandeSurPlace(empreinte,
                QualiteSurPlace.REPRESENTANT_LEGAL, Optional.of("Léo Roy")));

        refuser(session);

        assertThat(service().issue(session.enveloppe(), empreinte).statut()).isEqualTo(Statut.REFUSEE);
    }

    @Test
    @DisplayName("contrat — l'ouverture rend une session neuve, propre à la demande, encore à signer")
    void ouvrir() {
        EmpreinteDuContenu empreinte = empreinte();

        SessionDeSignaturePersonnelle une = service().ouvrir(demande(empreinte));
        SessionDeSignaturePersonnelle autre = service().ouvrir(demande(empreinte));

        assertThat(une.enveloppe()).isNotEqualTo(autre.enveloppe());
        assertThat(une.adresse().toString()).isNotBlank();
        assertThat(une.expireLe()).isAfter(Instant.now());
        assertThat(service().issue(une.enveloppe(), empreinte).statut()).isEqualTo(Statut.EN_COURS);
    }

    @Test
    @DisplayName("contrat — signée, l'enveloppe porte un sceau de ce fournisseur sur exactement l'empreinte demandée")
    void signee() {
        EmpreinteDuContenu empreinte = empreinte();
        SessionDeSignaturePersonnelle session = service().ouvrir(demande(empreinte));

        signer(session);
        IssueDeSignaturePersonnelle issue = service().issue(session.enveloppe(), empreinte);

        assertThat(issue.statut()).isEqualTo(Statut.SIGNEE);
        IssueDeSignaturePersonnelle.SignatureRecueillie signature = issue.signature().orElseThrow();
        assertThat(signature.signataire()).isNotBlank();
        assertThat(signature.sceau().fournisseur()).isEqualTo(service().fournisseur());
        assertThat(signature.sceau().empreinte()).isEqualTo(empreinte);
        assertThat(signature.signeeLe()).isAfter(Instant.now().minusSeconds(600));
    }

    @Test
    @DisplayName("contrat — refusée par le signataire, l'enveloppe le dit et ne porte aucune signature")
    void refusee() {
        EmpreinteDuContenu empreinte = empreinte();
        SessionDeSignaturePersonnelle session = service().ouvrir(demande(empreinte));

        refuser(session);

        IssueDeSignaturePersonnelle issue = service().issue(session.enveloppe(), empreinte);
        assertThat(issue.statut()).isEqualTo(Statut.REFUSEE);
        assertThat(issue.signature()).isEmpty();
    }

    @Test
    @DisplayName("contrat — annulée avant la signature, l'enveloppe est dite annulée; annuler deux fois est sans effet")
    void annulee() {
        EmpreinteDuContenu empreinte = empreinte();
        SessionDeSignaturePersonnelle session = service().ouvrir(demande(empreinte));

        service().annuler(session.enveloppe());
        service().annuler(session.enveloppe());

        assertThat(service().issue(session.enveloppe(), empreinte).statut()).isEqualTo(Statut.ANNULEE);
    }

    @Test
    @DisplayName("contrat — une enveloppe ne se lit pas pour une autre empreinte : jamais dite signée")
    void autreEmpreinte() {
        SessionDeSignaturePersonnelle session = service().ouvrir(demande(empreinte()));
        signer(session);

        assertThatThrownBy(() -> service().issue(session.enveloppe(), empreinte()))
                .isInstanceOf(ActeDeSignatureEnConflit.class);
    }

    @Test
    @DisplayName("contrat — une enveloppe inconnue est refusée, jamais dite signée")
    void inconnue() {
        EnveloppeDeSignature inconnue = new EnveloppeDeSignature(UUID.randomUUID().toString());

        assertThatThrownBy(() -> service().issue(inconnue, empreinte())).isInstanceOf(ActeDeSignatureEnConflit.class);
    }
}
