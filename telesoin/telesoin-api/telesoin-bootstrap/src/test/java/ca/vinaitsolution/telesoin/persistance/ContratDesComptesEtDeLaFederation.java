package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.IdentiteEtAccesDuContratJpa.contexte;
import static ca.vinaitsolution.telesoin.persistance.IdentiteEtAccesDuContratJpa.neuf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.donnees.ComptesEnVigueur;
import ca.vinaitsolution.telesoin.application.donnees.ComptesSubsistants;
import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne;
import ca.vinaitsolution.telesoin.domain.clientexterne.DepotClientsExternes;
import ca.vinaitsolution.telesoin.domain.clientexterne.IdentifiantDeClient;
import ca.vinaitsolution.telesoin.domain.identite.AccesLocalAutorise;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotAccesLocaux;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsInstitutionnelles;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonInstitutionnelle;
import ca.vinaitsolution.telesoin.domain.identite.LocataireEntra;
import ca.vinaitsolution.telesoin.domain.identite.MethodeDAuthentificationDuClient;
import ca.vinaitsolution.telesoin.domain.identite.MotifDAccesLocal;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.libelle.DepotPreferencesDeLangue;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.infrastructure.persistance.ContratDuDepotDesClientsExternes;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Contrat des ports des comptes, des accès et de la fédération portés en JPA au lot h-7 (US-609-h7, ADR-0229) — comptes
 * en vigueur et subsistants, langue retenue au profil, accès locaux autorisés, fournisseurs d'identités, liaisons
 * institutionnelles, clients de l'API d'échange externe —, joué sur chaque SGBD : chaque écrit se relit à l'identique;
 * un retrait, une levée ou une révocation se datent et la première fait foi; les identifiants de connexion restent
 * uniques sur toute la plateforme; rien ne franchit l'établissement.
 */
public interface ContratDesComptesEtDeLaFederation extends IdentiteEtAccesDuContratJpa {

    ComptesEnVigueur comptesEnVigueur();

    ComptesSubsistants comptesSubsistants();

    DepotPreferencesDeLangue depotDesPreferences();

    DepotAccesLocaux depotDesAccesLocaux();

    DepotConfigurationsDeFederation depotDesFederations();

    DepotLiaisonsInstitutionnelles depotDesLiaisons();

    DepotClientsExternes depotDesClientsExternes();

    private static AccesLocalAutorise acces(IdentifiantEtablissement ici, String compte, MotifDAccesLocal motif) {
        return new AccesLocalAutorise(ici, compte, motif, "Garde de nuit sans réseau", "admin.h7", LE,
                LE.plus(Duration.ofDays(30)));
    }

    private static ConfigurationDeFederation federation(IdentifiantEtablissement ici, boolean active,
                                                        LocataireEntra locataire) {
        String variable = "SECRET_" + ici.code().toUpperCase(Locale.ROOT).replace('-', '_');
        return new ConfigurationDeFederation(ici, "Entra du CISSS", URI.create("https://idp.exemple.ca/h7"),
                "client-" + ici.code(), new ReferenceDeSecret("env:" + variable),
                "preferred_username", locataire == null ? List.of() : List.of("profile", "email"),
                locataire == null ? null : "Approbation 2026-11", true, active, "admin.h7", LE,
                MethodeDAuthentificationDuClient.CERTIFICAT, locataire, locataire != null);
    }

    @Test
    @DisplayName("comptes : en vigueur s'il est actif dans un établissement ouvert; subsistant tant qu'il existe")
    default void comptesEnVigueurEtSubsistants() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement vide = etablissementNeuf();
        String actif = neuf("actif");
        String inactif = neuf("inactif");
        compte(ici, actif, true);
        compte(ici, inactif, false);
        ComptesEnVigueur enVigueur = sousLaPortee(ComptesEnVigueur.class, comptesEnVigueur());
        ComptesSubsistants subsistants = sousLaPortee(ComptesSubsistants.class, comptesSubsistants());

        assertThat(enVigueur.enVigueur(actif, ici)).isTrue();
        assertThat(enVigueur.enVigueur(inactif, ici)).as("désactivé").isFalse();
        assertThat(enVigueur.enVigueur(neuf("inconnu"), ici)).isFalse();
        assertThat(enVigueur.enVigueur(actif, vide)).as("nommé depuis un autre établissement").isFalse();
        assertThat(subsistants.subsiste(inactif, ici)).isTrue();
        assertThat(subsistants.subsiste(actif, vide)).isFalse();
        assertThat(subsistants.auMoinsUnDans(ici)).isTrue();
        assertThat(subsistants.auMoinsUnDans(vide)).isFalse();

        etat(ici, "SUSPENDU");
        assertThat(enVigueur.enVigueur(actif, ici)).as("établissement suspendu").isFalse();
        assertThat(subsistants.subsiste(actif, ici)).isTrue();
    }

    @Test
    @DisplayName("langue : retenue au compte de la personne seule, relue; refusée pour une identité sans compte")
    default void langueRetenueAuProfil() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        String personne = neuf("personne");
        String collegue = neuf("collegue");
        compte(ici, personne, true);
        compte(ici, collegue, true);
        compte(ailleurs, personne, true);
        DepotPreferencesDeLangue preferences = sousLaPortee(DepotPreferencesDeLangue.class, depotDesPreferences());

        assertThat(preferences.preferee(ici, personne)).isEmpty();
        preferences.retenir(ici, personne, new LangueDeLibelle("en"));

        assertThat(preferences.preferee(ici, personne)).contains(new LangueDeLibelle("en"));
        assertThat(preferences.preferee(ici, collegue)).isEmpty();
        assertThat(preferences.preferee(ailleurs, personne)).as("même identité, autre établissement").isEmpty();
        assertThatThrownBy(() -> preferences.retenir(ici, neuf("inconnu"), LangueDeLibelle.FRANCAIS))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("accès locaux : remplacés par la nouvelle autorisation, retirés une fois, réautorisables, cloisonnés")
    default void accesLocaux() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotAccesLocaux depot = sousLaPortee(DepotAccesLocaux.class, depotDesAccesLocaux());
        depot.enregistrer(acces(ici, "inf.roy", MotifDAccesLocal.URGENCE));
        depot.enregistrer(acces(ici, "adm.bell", MotifDAccesLocal.EXPLOITATION));
        depot.enregistrer(acces(ici, "inf.roy", MotifDAccesLocal.CONTINUITE));

        assertThat(depot.de(ici, "inf.roy")).contains(acces(ici, "inf.roy", MotifDAccesLocal.CONTINUITE));
        assertThat(depot.deLEtablissement(ici)).extracting(AccesLocalAutorise::compte)
                .containsExactly("adm.bell", "inf.roy");
        assertThat(depot.deLEtablissement(ailleurs)).isEmpty();
        assertThat(depot.de(ailleurs, "inf.roy")).isEmpty();

        depot.retirer(ici, "inf.roy", "admin.h7", LE.plusSeconds(60));
        depot.retirer(ici, "inf.roy", "autre.admin", LE.plusSeconds(120));
        assertThat(depot.de(ici, "inf.roy")).isEmpty();
        assertThat(jdbcDeLApplication().queryForObject("select retire_par from acces_local_autorise "
                + "where etablissement = ? and compte = ?", String.class, ici.code(), "inf.roy"))
                .as("le premier retrait fait foi").isEqualTo("admin.h7");

        depot.enregistrer(acces(ici, "inf.roy", MotifDAccesLocal.URGENCE));
        assertThat(depot.de(ici, "inf.roy")).as("réautorisé après retrait")
                .contains(acces(ici, "inf.roy", MotifDAccesLocal.URGENCE));
    }

    @Test
    @DisplayName("fédération : une ligne par établissement, modifiée en place; les actives se lisent sous la portée")
    default void fournisseursDIdentites() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotConfigurationsDeFederation depot = sousLaPortee(DepotConfigurationsDeFederation.class,
                depotDesFederations());
        LocataireEntra locataire = LocataireEntra.ouAucun("0b9e3c1a-5f42-4d8e-9a3b-2c7d6e5f4a31");

        assertThat(depot.de(ici)).isEmpty();
        depot.enregistrer(federation(ici, false, null));
        assertThat(depot.de(ici)).contains(federation(ici, false, null));
        assertThat(sous(ici, depotDesFederations()::actives)).isEmpty();

        depot.enregistrer(federation(ici, true, locataire));
        depot.enregistrer(federation(ailleurs, true, null));
        assertThat(depot.de(ici)).contains(federation(ici, true, locataire));
        assertThat(sous(ici, depotDesFederations()::actives)).as("seule la sienne, sous sa portée")
                .containsExactly(federation(ici, true, locataire));
        assertThat(jdbcDeLApplication().queryForObject("select count(*) from federation_etablissement "
                + "where etablissement = ?", Long.class, ici.code())).isOne();
    }

    @Test
    @DisplayName("liaisons : relues par sujet, par compte et par objet; un sujet en vigueur ne se lie qu'une fois")
    default void liaisonsInstitutionnelles() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotLiaisonsInstitutionnelles depot = sousLaPortee(DepotLiaisonsInstitutionnelles.class, depotDesLiaisons());
        SujetInstitutionnel sujet = new SujetInstitutionnel("https://idp.exemple.ca/h7", neuf("sub"));
        LiaisonInstitutionnelle liaison = new LiaisonInstitutionnelle(ici, sujet, "inf.roy", LE,
                "0b9e3c1a-5f42-4d8e-9a3b-2c7d6e5f4a31", "objet-entra-roy");
        depot.lier(liaison);
        depot.lier(new LiaisonInstitutionnelle(ici, new SujetInstitutionnel(sujet.emetteur(), neuf("sub")), "adm.bell",
                LE, null, null));

        assertThat(depot.duSujet(ici, sujet)).contains(liaison);
        assertThat(depot.duCompte(ici, sujet.emetteur(), "inf.roy")).contains(liaison);
        assertThat(depot.duCompte(ici, "https://autre.exemple.ca", "inf.roy")).isEmpty();
        assertThat(depot.duSujet(ailleurs, sujet)).isEmpty();
        assertThat(depot.deLObjet(ici, sujet.emetteur(), "objet-entra-roy")).as("ADR-0261").contains(liaison);
        assertThat(depot.deLObjet(ici, "https://autre.exemple.ca", "objet-entra-roy")).isEmpty();
        assertThat(depot.deLObjet(ailleurs, sujet.emetteur(), "objet-entra-roy")).isEmpty();
        assertThatThrownBy(() -> depot.lier(new LiaisonInstitutionnelle(ici, sujet, "autre.compte", LE.plusSeconds(1),
                null, null))).as("même sujet, deux comptes").isInstanceOf(DataIntegrityViolationException.class);
        assertThat(depot.duSujet(ici, sujet)).contains(liaison);
    }

    @Test
    @DisplayName("clients externes : relus avec leur révocation; la première révocation fait foi; identifiant unique "
            + "sur la plateforme, retrouvé depuis tout établissement")
    default void clientsExternes() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotClientsExternes depot = sousLaPortee(DepotClientsExternes.class, depotDesClientsExternes());
        ClientExterne premier = ContratDuDepotDesClientsExternes.client(ici, neuf("client"), LE);
        ClientExterne second = ContratDuDepotDesClientsExternes.client(ici, neuf("client"), LE);
        depot.enregistrer(premier);
        depot.enregistrer(second);

        assertThat(depot.deLEtablissement(contexte(ici))).as("même instant : le dernier inscrit d'abord")
                .containsExactly(second, premier);
        assertThat(depot.client(contexte(ici), premier.identifiant())).contains(premier);
        assertThat(depot.client(contexte(ailleurs), premier.identifiant())).isEmpty();
        assertThat(depotDesClientsExternes().parIdentifiantDeClient(premier.client())).contains(premier);
        assertThat(depotDesClientsExternes().parIdentifiantDeClient(new IdentifiantDeClient(neuf("absent")))).isEmpty();
        assertThat(sous(ailleurs, () -> depotDesClientsExternes().identifiantPris(premier.client()))).isTrue();
        assertThat(depotDesClientsExternes().identifiantPris(new IdentifiantDeClient(neuf("libre")))).isFalse();
        assertThatThrownBy(() -> depot.enregistrer(ContratDuDepotDesClientsExternes.client(ailleurs,
                premier.client().valeur(), LE))).isInstanceOf(DataIntegrityViolationException.class);

        ClientExterne revoque = premier.revoquer(new ClientExterne.Revocation(
                new ClientExterne.Trace("admin.h7", LE.plusSeconds(60)), "Jeton compromis"));
        assertThat(depot.revoquer(revoque)).isTrue();
        assertThat(depot.revoquer(premier.revoquer(new ClientExterne.Revocation(
                new ClientExterne.Trace("autre.admin", LE.plusSeconds(120)), "Seconde")))).isFalse();
        assertThat(depot.client(contexte(ici), premier.identifiant())).contains(revoque);
        assertThatThrownBy(() -> depot.revoquer(second)).as("sans révocation à inscrire")
                .isInstanceOf(NoSuchElementException.class);
    }
}
