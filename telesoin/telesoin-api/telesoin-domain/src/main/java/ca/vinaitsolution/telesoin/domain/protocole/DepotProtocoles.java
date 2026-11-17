package ca.vinaitsolution.telesoin.domain.protocole;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Port d'accès au paramétrage versionné : règles d'alerte d'un protocole et seuils d'un usager.
 *
 * <p>Les deux lectures sont <strong>datées</strong>. Une mesure retransmise après une coupure doit
 * s'évaluer avec le paramétrage en vigueur à sa date de prise, et non avec le paramétrage courant
 * (décision d'architecture AD-03, question 15 de l'avis).
 */
public interface DepotProtocoles {

    List<RegleAlerte> reglesApplicables(String codeProtocole, int numeroVersion);

    Optional<JeuDeSeuils> seuilsEnVigueur(IdentifiantUsager usager, Instant aLaDate);

    void enregistrerSeuils(JeuDeSeuils seuils);
}
