package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Port d'accès aux questionnaires et à leurs réponses. */
public interface DepotQuestionnaires {

    /** Version en vigueur d'un questionnaire à une date donnée — jamais « la plus récente ». */
    Optional<VersionQuestionnaire> versionEnVigueur(String codeQuestionnaire, Instant aLaDate);

    /** Questionnaires rattachés à un protocole, dans leur version applicable. */
    List<VersionQuestionnaire> pourProtocole(String codeProtocole, int numeroVersionProtocole,
                                             Instant aLaDate);

    void enregistrerReponse(ReponseQuestionnaire reponse);

    List<ReponseQuestionnaire> reponsesDe(ContexteAutorisation contexte, IdentifiantUsager usager,
                                          int limite);
}
