package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import jakarta.servlet.http.HttpSession;
import java.util.Optional;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Ferme une session et en laisse la trace au journal de son établissement (devis 18.13; ADR-0031).
 *
 * <p>Un seul endroit ferme, pour toutes les causes — déconnexion demandée, inactivité, revalidation
 * échue, compte retiré : une fermeture écrite à quatre endroits aurait fini par en oublier un, et
 * c'est précisément la fermeture oubliée qu'une enquête sur un poste partagé chercherait.
 *
 * <p>L'identité est lue <em>avant</em> l'invalidation : après, la session ne dit plus rien. Une
 * session sans identité déposée (requête anonyme, en-têtes de développement) se ferme sans trace :
 * il n'y a personne à qui l'imputer.
 */
@Component
public class FermetureDeSession {

    /** Causes consignées : un vocabulaire fermé, pour qu'une recherche au journal technique aboutisse. */
    public static final String DECONNEXION = "déconnexion";
    public static final String INACTIVITE = "inactivité";
    public static final String REVALIDATION = "revalidation institutionnelle échue";
    public static final String COMPTE_RETIRE = "compte retiré ou détruit";

    private final JournalDesAuthentifications journal;

    public FermetureDeSession(JournalDesAuthentifications journal) {
        this.journal = journal;
    }

    public void fermer(HttpSession session, String cause) {
        Optional<UtilisateurTelesoin> identite = EtablirLaSessionHttp.identiteDeposee(session);
        Optional<String> compte = EtablirLaSessionHttp.compteDeConnexion(session);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        identite.ifPresent(utilisateur -> journal.fermeture(utilisateur.etablissement(),
                compte.orElse(utilisateur.identifiant()), cause));
    }
}
