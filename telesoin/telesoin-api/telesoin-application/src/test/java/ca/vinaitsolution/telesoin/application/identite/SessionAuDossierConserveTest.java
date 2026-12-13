package ca.vinaitsolution.telesoin.application.identite;

import static ca.vinaitsolution.telesoin.application.identite.AuthentificationEnMemoire.CALCUL;
import static ca.vinaitsolution.telesoin.application.identite.AuthentificationEnMemoire.EMPREINTES;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 19.7, US-647 (ADR-0244) — la session d'un usager dont le dossier a été versé dans un autre s'ouvre au
 * dernier dossier conservé, et le journal le dit; le compte garde sa propre identité, que la session porte à part.
 */
@DisplayName("Session de l'usager au dossier conservé (US-647)")
class SessionAuDossierConserveTest {

    private static final IdentifiantEtablissement SQ_CN = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-12-12T14:00:00Z");
    private static final String MOT_DE_PASSE = "MotDePasseAssezLong!";
    private static final String VERSE = "00000647-0000-4000-8000-000000000001";
    private static final String CONSERVE = "00000647-0000-4000-8000-000000000002";
    private static final DossiersEnVigueur FUSION = (etablissement, dossier) ->
            VERSE.equals(dossier) ? CONSERVE : dossier;

    private final AuthentificationEnMemoire memoire = new AuthentificationEnMemoire();
    private OuvrirUneSession ouvrirUneSession;

    @BeforeEach
    void preparer() {
        memoire.secondFacteurImpose = false;
        memoire.etablissements.enregistrer(Etablissement.inscrire(SQ_CN, "Capitale-Nationale", "essai", MAINTENANT));
        Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
        OuvrirUneSession.Encadrement trois = memoire.encadrement(horloge);
        ouvrirUneSession = new OuvrirUneSession(memoire.facteurs, CALCUL, memoire.comptes, memoire.etablissements,
                EMPREINTES, new OuvrirUneSession.Encadrement(trois.regles(), trois.journal(), horloge, FUSION));
    }

    private OuvrirUneSession.SessionOuverte entrer(String identifiant, String metier, Role role) {
        memoire.comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, metier,
                SQ_CN, "Rita Tremblay", Set.of(role), EMPREINTES.calculer(MOT_DE_PASSE), false), MAINTENANT));
        return ouvrirUneSession.executer(new OuvrirUneSession.Identifiants(identifiant, MOT_DE_PASSE)).session();
    }

    @Test
    @DisplayName("le compte du dossier versé ouvre une session au dossier conservé, consignée au journal")
    void auDossierConserve() {
        OuvrirUneSession.SessionOuverte session = entrer("rita-verse", VERSE, Role.ROLE_TS_USAGER);

        assertThat(session.identifiant()).isEqualTo(CONSERVE);
        assertThat(session.identiteDuCompte()).isEqualTo(VERSE);
        assertThat(session.identifiantDeConnexion()).isEqualTo("rita-verse");
        assertThat(memoire.journal.contient("REUSSITE|SQ-CN|rita-verse|session ouverte au dossier conservé")).isTrue();
    }

    @Test
    @DisplayName("un dossier jamais versé garde son identité, sans ligne de plus au journal")
    void sansFusion() {
        OuvrirUneSession.SessionOuverte session = entrer("rita-conserve", CONSERVE, Role.ROLE_TS_USAGER);

        assertThat(session.identifiant()).isEqualTo(CONSERVE).isEqualTo(session.identiteDuCompte());
        assertThat(memoire.journal.contient("REUSSITE|SQ-CN|rita-conserve|session ouverte au dossier conservé"))
                .isFalse();
    }

    @Test
    @DisplayName("le personnel n'est jamais redirigé, même si son identité métier nommait un dossier versé")
    void personnel() {
        assertThat(entrer("inf.tremblay", VERSE, Role.ROLE_TS_INTERVENANT).identifiant()).isEqualTo(VERSE);
        assertThat(entrer("inf.roy", null, Role.ROLE_TS_INTERVENANT).identifiant()).isEqualTo("inf.roy");
    }

    @Test
    @DisplayName("une session sans identité de compte distincte porte la sienne")
    void identiteParDefaut() {
        OuvrirUneSession.SessionOuverte session = new OuvrirUneSession.SessionOuverte("x", "X", "SQ-CN", "CN",
                java.util.List.of(), false, "x", null, null);

        assertThat(session.identiteDuCompte()).isEqualTo("x");
    }
}
