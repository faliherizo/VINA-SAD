package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.identite.ConfigurerLaFederationCitoyenne;
import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.application.identite.ReglesDeConnexion;
import ca.vinaitsolution.telesoin.application.identite.SeConnecterParIdentiteNumerique;
import ca.vinaitsolution.telesoin.application.usager.ActiverParIdentiteNumerique;
import ca.vinaitsolution.telesoin.application.usager.OuvrirLeCompteInvite;
import ca.vinaitsolution.telesoin.application.usager.ReprendreLeCompteParLInvitation;
import ca.vinaitsolution.telesoin.application.usager.SecondFacteurDeLUsager;
import ca.vinaitsolution.telesoin.application.usager.UniteDeLActivation;
import ca.vinaitsolution.telesoin.domain.identite.CoffreDeSecrets;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotFederationsCitoyennes;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.GenerateurDEtat;
import ca.vinaitsolution.telesoin.domain.identite.ProtocoleDeFederation;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.usager.AleaDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.infrastructure.securite.AssertionDuClient;
import ca.vinaitsolution.telesoin.infrastructure.securite.FederationOidc;
import ca.vinaitsolution.telesoin.infrastructure.securite.GardeDesAdressesSortantes;
import ca.vinaitsolution.telesoin.infrastructure.securite.MetadonneesOidc;
import ca.vinaitsolution.telesoin.infrastructure.securite.ValidationDuJetonDIdentite;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Identité numérique citoyenne — en cible le SQIN, simulé en démonstration (US-649, ADR-0264; devis 18.1, 18.2, 18.4,
 * 18.12) : désactivée tant qu'un établissement ne l'a pas déclarée à l'écran d'exploitation (DYN-05).
 *
 * <p>Le protocole est l'OpenID Connect du personnel (PKCE S256, état, nonce, portée {@code openid} seule), avec sa
 * propre adresse de retour : il n'est pas exposé comme {@link ProtocoleDeFederation}, pour que la porte du personnel ne
 * puisse jamais le recevoir par injection.
 */
@Configuration
public class ConfigurationIdentiteNumerique {

    private static final Duration DELAI_MAXIMAL = Duration.ofSeconds(15);

    /** Le protocole du fournisseur citoyen, sous un type que seule l'identité numérique consomme. */
    public record ProtocoleCitoyen(ProtocoleDeFederation protocole) {
    }

    @Bean
    public ProtocoleCitoyen protocoleCitoyen(ObjectMapper lecteur, CoffreDeSecrets coffre, Clock horloge,
                                             MetadonneesOidc metadonnees, GenerateurDEtat generateurDEtat,
                                             @Value("${telesoin.federation.retour}") String retourDuPersonnel,
                                             @Value("${telesoin.identite-numerique.retour:}") String retour,
                                             @Value("${telesoin.federation.reseaux-internes-permis:false}")
                                             boolean reseauxInternesPermis) {
        return new ProtocoleCitoyen(new FederationOidc(new FederationOidc.Collaborateurs(
                GardeDesAdressesSortantes.client(DELAI_MAXIMAL, reseauxInternesPermis), lecteur, metadonnees,
                new ValidationDuJetonDIdentite(metadonnees, horloge), coffre,
                new AssertionDuClient(horloge, generateurDEtat)), adresseDeRetour(retourDuPersonnel, retour)));
    }

    /** L'adresse déclarée, ou celle du personnel dont le dernier segment de chemin désigne l'identité numérique. */
    static String adresseDeRetour(String retourDuPersonnel, String retour) {
        if (retour != null && !retour.isBlank()) {
            return retour.strip();
        }
        return retourDuPersonnel.strip().replace("/api/session/federation/retour",
                "/api/session/identite-numerique/retour");
    }

    @Bean
    public SeConnecterParIdentiteNumerique seConnecterParIdentiteNumerique(
            DepotFederationsCitoyennes federations, ProtocoleCitoyen protocole, GenerateurDEtat generateurDEtat,
            DepotLiaisonsALIdentiteNumerique liaisons, DepotComptes comptes, OuvrirUneSession ouvrirUneSession,
            ReglesDeConnexion regles, JournalDesAuthentifications journal, Clock horloge) {
        return new SeConnecterParIdentiteNumerique(new SeConnecterParIdentiteNumerique.Federation(federations,
                protocole.protocole(), generateurDEtat, liaisons), comptes, ouvrirUneSession,
                new OuvrirUneSession.Encadrement(regles, journal, horloge));
    }

    /** Une transaction pour la vérification de la preuve, une autre pour l'ouverture et la liaison, comme ADR-0244. */
    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public ActiverParIdentiteNumerique activerParIdentiteNumerique(
            DepotInvitationsAuPortailDeLUsager invitations, DepotUsagers usagers, DepotComptes comptes,
            DepotFederationsCitoyennes federations, ProtocoleCitoyen protocole, GenerateurDEtat generateurDEtat,
            DepotLiaisonsALIdentiteNumerique liaisons, OuvrirLeCompteInvite ouverture,
            ReprendreLeCompteParLInvitation reprise, SecondFacteurDeLUsager secondFacteur, AleaDesInvitations alea,
            TransactionTemplate transactions, JournalDesAuthentifications journal, Clock horloge) {
        UniteDeLActivation unite = new UniteDeLActivation() {
            @Override
            public <T> T executer(Supplier<T> travail) {
                return transactions.execute(statut -> travail.get());
            }
        };
        return new ActiverParIdentiteNumerique(new ActiverParIdentiteNumerique.Sources(invitations, usagers, comptes),
                new ActiverParIdentiteNumerique.Federation(federations, protocole.protocole(), generateurDEtat,
                        liaisons),
                new ActiverParIdentiteNumerique.Regles(ouverture, reprise, secondFacteur, alea, unite, journal,
                        horloge));
    }

    @Bean
    public ConfigurerLaFederationCitoyenne configurerLaFederationCitoyenne(DepotFederationsCitoyennes federations,
                                                                           DepotEtablissements etablissements,
                                                                           CoffreDeSecrets coffre, Clock horloge) {
        return new ConfigurerLaFederationCitoyenne(federations, etablissements, coffre, horloge);
    }
}
