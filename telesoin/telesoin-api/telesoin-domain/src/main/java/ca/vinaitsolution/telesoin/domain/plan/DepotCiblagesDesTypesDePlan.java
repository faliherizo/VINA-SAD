package ca.vinaitsolution.telesoin.domain.plan;

/** Port des ciblages des types de plan (ADR-0056), en ajout seul : cibler, c'est ajouter une définition. */
public interface DepotCiblagesDesTypesDePlan extends LectureDesCiblagesDesTypesDePlan {

    void definir(CiblageDuTypeDePlan ciblage);
}
