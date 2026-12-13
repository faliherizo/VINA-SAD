package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.application.donnees.ComptesEnVigueur;
import ca.vinaitsolution.telesoin.application.identite.DossiersEnVigueur;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Optional;
import org.springframework.lang.NonNull;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuse la requête d'une session dont le compte n'est plus en vigueur (FONC-S06, FONC-S07; annexe
 * 10.23.06 A; DYN-SA-02).
 *
 * <p>La session garde côté serveur l'identité déposée à son ouverture ({@link EtablirLaSessionHttp}),
 * et rien ne l'avertissait que le compte venait d'être détruit ou désactivé, ni que son établissement
 * était suspendu ou entrait en clôture : l'usager effacé sur instruction, la personne dont
 * l'administration venait de fermer le compte, le personnel d'un établissement dont le contrat
 * prenait fin, tous continuaient d'agir jusqu'à l'expiration de la session. Chaque requête relit donc
 * son compte ({@link ComptesEnVigueur} : existant, actif, établissement actif — les conditions de la
 * connexion); sinon, la session est invalidée et la requête reçoit 401, sans atteindre aucun
 * contrôleur.
 *
 * <p>Seule l'identité <em>déposée dans la session</em> est contrôlée : celle des en-têtes de
 * développement ({@link FiltreIdentite}) ne correspond à aucun compte, et ne vit que le temps d'une
 * requête. Lire l'attribut de session plutôt que le contexte courant évite aussi de dépendre de
 * l'ordre dans lequel ces deux filtres s'exécutent.
 *
 * <p>Pas un bean Spring, pour la même raison que {@link FiltreIdentite} : la configuration de
 * sécurité l'instancie, sans quoi le conteneur l'enregistrerait une seconde fois hors de la chaîne.
 */
public class FiltreSessionEnVigueur extends OncePerRequestFilter {

    static final String REVOCATION = "revocation";

    private final ComptesEnVigueur comptes;
    private final DossiersEnVigueur dossiers;
    private final FermetureDeSession fermeture;

    public FiltreSessionEnVigueur(ComptesEnVigueur comptes, FermetureDeSession fermeture) {
        this(comptes, DossiersEnVigueur.AUCUNE_FUSION, fermeture);
    }

    public FiltreSessionEnVigueur(ComptesEnVigueur comptes, DossiersEnVigueur dossiers, FermetureDeSession fermeture) {
        this.comptes = comptes;
        this.dossiers = dossiers;
        this.fermeture = fermeture;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest requete, @NonNull HttpServletResponse reponse,
                                    @NonNull FilterChain chaine) throws ServletException, IOException {
        HttpSession session = requete.getSession(false);
        Optional<UtilisateurTelesoin> utilisateur = EtablirLaSessionHttp.identiteDeposee(session);
        if (utilisateur.isPresent() && !enVigueur(utilisateur.get())) {
            fermeture.fermer(session, FermetureDeSession.COMPTE_RETIRE);
            // Le code dit à l'application mobile d'effacer ce qu'elle garde (critères 16.11 et 23.9, ADR-0118).
            RefusDeSession.ecrire(reponse, HttpServletResponse.SC_UNAUTHORIZED, REVOCATION,
                    "Votre accès a été retiré par votre établissement.");
            return;
        }
        chaine.doFilter(requete, reponse);
    }

    private boolean enVigueur(UtilisateurTelesoin utilisateur) {
        return comptes.enVigueur(utilisateur.identiteDuCompte(), utilisateur.etablissement())
                && utilisateur.porteLeDossierEnVigueur(dossiers);
    }
}
