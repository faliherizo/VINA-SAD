package ca.vinaitsolution.telesoin.infrastructure.cloisonnement;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Portée de la base pour le fil d'exécution courant, posée dans la session de chaque connexion par le
 * {@link ContexteSession} du SGBD servi (critère 13.9, ADR-0090, ADR-0223) : variables de session et rôle sur
 * PostgreSQL, {@code SESSION_CONTEXT} sur SQL Server.
 *
 * <p>Ordre de résolution, du plus précis au plus général :
 * <ol>
 *   <li>la restriction à un établissement posée sur ce fil par {@link AspectDuCloisonnement}, ou un contournement
 *       qui l'emporte sur l'identité ({@link MotifDeContournement#prevautSurLIdentite()});</li>
 *   <li>l'utilisateur authentifié : son établissement, ou le contournement {@link MotifDeContournement#EXPLOITATION}
 *       pour la super-administration de la plateforme;</li>
 *   <li>le contournement nommé ouvert sur ce fil par {@link HorsCloisonnement};</li>
 *   <li>sinon, {@link PorteeDeLaBase.Aucune} : un traitement qui a oublié son contexte ne lit rien, au lieu de
 *       tout lire.</li>
 * </ol>
 *
 * <p>La portée est appliquée à chaque emprunt de connexion ({@link SourceDeDonneesCloisonnee}), et de nouveau à la
 * connexion de la transaction en cours quand elle change pendant celle-ci.
 */
public class CloisonnementDeLaBase {

    private static final Logger JOURNAL = LoggerFactory.getLogger(CloisonnementDeLaBase.class);

    private final ThreadLocal<PorteeDeLaBase> porteeDuFil = new ThreadLocal<>();
    private final ThreadLocal<Boolean> identiteEnCoursDeLecture = new ThreadLocal<>();
    private final ContexteSession contexte;
    private DataSource source;

    /** @param contexte façon de poser la portée dans la session du SGBD servi, choisie par la configuration */
    public CloisonnementDeLaBase(ContexteSession contexte) {
        this.contexte = Objects.requireNonNull(contexte, "contexte de session");
    }

    /** Source de données dont la transaction en cours reçoit les changements de portée. */
    void surveiller(DataSource sourceCloisonnee) {
        this.source = sourceCloisonnee;
    }

    /** Portée effective du fil courant. */
    public PorteeDeLaBase courante() {
        PorteeDeLaBase explicite = porteeDuFil.get();
        if (explicite instanceof PorteeDeLaBase.UnEtablissement || explicite instanceof PorteeDeLaBase.HorsCloisonnement
                contournement && contournement.motif().prevautSurLIdentite()) {
            return explicite;
        }
        return deLUtilisateurAuthentifie()
                .orElseGet(() -> explicite == null ? new PorteeDeLaBase.Aucune() : explicite);
    }

    /*
     * Une identité authentifiée l'emporte sur un contournement ouvert plus haut sur le fil : l'ouverture de session
     * travaille hors cloisonnement jusqu'à ce que la personne soit connue, puis sous son établissement.
     *
     * Lire l'identité peut emprunter une connexion — les sessions HTTP partagées sont en base (ADR-0049) : cet emprunt
     * imbriqué ne relit pas l'identité, qui n'est pas encore connue, et travaille sans établissement. Les tables des
     * sessions ne portent pas d'établissement.
     */
    private Optional<PorteeDeLaBase> deLUtilisateurAuthentifie() {
        if (Boolean.TRUE.equals(identiteEnCoursDeLecture.get())) {
            return Optional.empty();
        }
        identiteEnCoursDeLecture.set(Boolean.TRUE);
        try {
            return deLAuthentification(SecurityContextHolder.getContext().getAuthentication());
        } finally {
            identiteEnCoursDeLecture.remove();
        }
    }

    private static Optional<PorteeDeLaBase> deLAuthentification(Authentication authentification) {
        if (authentification == null || !authentification.isAuthenticated()
                || !(authentification.getPrincipal() instanceof UtilisateurTelesoin utilisateur)) {
            return Optional.empty();
        }
        return Optional.of(utilisateur.roles().contains(Role.ROLE_TS_SUPER_ADMIN)
                ? new PorteeDeLaBase.HorsCloisonnement(MotifDeContournement.EXPLOITATION)
                : new PorteeDeLaBase.UnEtablissement(utilisateur.etablissement()));
    }

    /**
     * Exécute le traitement hors cloisonnement, pour ce motif; consigné au journal technique.
     */
    public <T> T contourner(MotifDeContournement motif, Supplier<T> traitement) {
        try (PorteeOuverte ouverte = ouvrirUnContournement(motif)) {
            return traitement.get();
        }
    }

    /**
     * Exécute le traitement restreint à cet établissement.
     *
     * <p>Une restriction ne fait jamais changer d'établissement : sous la portée d'un autre établissement, le
     * traitement garde cette portée-là, et la base lui refuse ce qui n'en est pas. Elle ne fait que resserrer une
     * portée vide ou un contournement.
     */
    public <T> T restreindreA(IdentifiantEtablissement etablissement, Supplier<T> traitement) {
        if (courante() instanceof PorteeDeLaBase.UnEtablissement) {
            return traitement.get();
        }
        return dans(new PorteeDeLaBase.UnEtablissement(etablissement), traitement);
    }

    private <T> T dans(PorteeDeLaBase portee, Supplier<T> traitement) {
        try (PorteeOuverte ouverte = ouvrir(portee)) {
            return traitement.get();
        }
    }

    /**
     * Ouvre un contournement nommé sur ce fil jusqu'à la fermeture de la valeur rendue; consigné au journal technique.
     *
     * <p>Pour un cadre qui découpe un traitement en appels séparés — avant, pendant, après — et ne peut l'envelopper
     * d'un seul appel, comme les crochets d'un exécuteur de scénarios. Ailleurs, préférer
     * {@link #contourner(MotifDeContournement, Supplier)}.
     */
    public PorteeOuverte ouvrirUnContournement(MotifDeContournement motif) {
        JOURNAL.info("Contournement du cloisonnement de la base : {}.", motif);
        return ouvrir(new PorteeDeLaBase.HorsCloisonnement(motif));
    }

    private PorteeOuverte ouvrir(PorteeDeLaBase portee) {
        PorteeDeLaBase precedente = porteeDuFil.get();
        porteeDuFil.set(portee);
        appliquerALaTransactionEnCours();
        return new PorteeOuverte(precedente);
    }

    /** Portée posée sur le fil; sa fermeture rend la précédente. */
    public final class PorteeOuverte implements AutoCloseable {

        private final PorteeDeLaBase precedente;

        private PorteeOuverte(PorteeDeLaBase precedente) {
            this.precedente = precedente;
        }

        @Override
        public void close() {
            if (precedente == null) {
                porteeDuFil.remove();
            } else {
                porteeDuFil.set(precedente);
            }
            appliquerALaTransactionEnCours();
        }
    }

    /** Pose la portée courante sur cette connexion. */
    public void appliquer(Connection connexion) throws SQLException {
        contexte.ouvrir(connexion, courante());
    }

    /*
     * La connexion d'une transaction ouverte a été empruntée sous l'ancienne portée : elle reçoit la nouvelle.
     * Une transaction déjà en échec refuse toute instruction; elle sera annulée, et la connexion reprendra une
     * portée à son prochain emprunt.
     */
    private void appliquerALaTransactionEnCours() {
        if (source == null || !TransactionSynchronizationManager.isActualTransactionActive()
                || !(TransactionSynchronizationManager.getResource(source) instanceof ConnectionHolder detenteur)
                || detenteur.getConnectionHandle() == null) {
            return;
        }
        try {
            if (sAppliqueA(detenteur.getConnection())) {
                appliquer(detenteur.getConnection());
            }
        } catch (SQLException echec) {
            JOURNAL.warn("Portée de la base non reportée sur la transaction en cours (état SQL {}).", echec.getSQLState());
        }
    }

    /*
     * Vrai si la connexion parle au SGBD de ce contexte de session. Une autre base — la base en mémoire du poste de
     * développement — n'a pas de politique à lire : rien n'y est posé.
     */
    boolean sAppliqueA(Connection connexion) throws SQLException {
        return contexte.sgbd().nomDuProduit().equals(connexion.getMetaData().getDatabaseProductName());
    }
}
