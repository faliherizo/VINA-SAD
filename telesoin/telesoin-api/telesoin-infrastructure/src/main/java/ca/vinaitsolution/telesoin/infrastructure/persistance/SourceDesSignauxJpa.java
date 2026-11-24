package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.securite.Occurrence;
import ca.vinaitsolution.telesoin.domain.securite.RegleDeDetection;
import ca.vinaitsolution.telesoin.domain.securite.SourceDesSignaux;
import ca.vinaitsolution.telesoin.domain.securite.SujetObserve;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Relit, pour la détection (FONC-S08), les traces que la plateforme écrit déjà : refus au journal,
 * verrous de compte, trames d'appareils sans appairage.
 *
 * <p>Le verrou d'un compte n'est pas journalisé : seule sa fin ({@code verrouille_jusqua}) est
 * conservée, et elle s'efface à la connexion suivante. L'instant du verrouillage s'en déduit par la
 * durée fixe du verrou; c'est pourquoi l'ordonnanceur repasse plus souvent que cette durée.
 */
@Repository
public class SourceDesSignauxJpa implements SourceDesSignaux {

    private static final Duration VERROU = CompteUtilisateur.DUREE_DE_VERROUILLAGE;

    private final RepositoriesDeSecurite.SignauxDeSecurite signaux;

    private final CloisonnementDeLaBase cloisonnement;

    public SourceDesSignauxJpa(RepositoriesDeSecurite.SignauxDeSecurite signaux, CloisonnementDeLaBase cloisonnement) {
        this.signaux = signaux;
        this.cloisonnement = cloisonnement;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Occurrence> occurrences(IdentifiantEtablissement etablissement, Instant depuis, Instant jusqua) {
        String code = etablissement.code();
        List<Occurrence> occurrences = new ArrayList<>();
        ajouter(occurrences, RegleDeDetection.REFUS_REPETES, signaux.refus(code, depuis, jusqua), UnaryOperator.identity());
        ajouter(occurrences, RegleDeDetection.VERROUILLAGE_DE_COMPTE,
                signaux.finsDeVerrou(code, depuis.plus(VERROU), jusqua.plus(VERROU)), fin -> fin.minus(VERROU));
        // Les trames d'appareils inconnus n'ont pas d'établissement (ADR-0090) : relues nommément hors cloisonnement,
        // rapprochées du dernier appairage de l'appareil dans cet établissement.
        ajouter(occurrences, RegleDeDetection.TRAME_D_APPAREIL_INCONNU, cloisonnement.contourner(
                MotifDeContournement.APPAREIL_INCONNU, () -> signaux.tramesInconnues(code, depuis, jusqua)),
                UnaryOperator.identity());
        return occurrences;
    }

    private static void ajouter(List<Occurrence> occurrences, RegleDeDetection regle, List<Object[]> lignes,
                                UnaryOperator<Instant> instant) {
        for (Object[] ligne : lignes) {
            occurrences.add(new Occurrence(new SujetObserve(regle, (String) ligne[0]), instant.apply((Instant) ligne[1])));
        }
    }
}
