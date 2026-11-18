--liquibase formatted sql

--changeset telesoin:064-fuseau-des-rappels-facultatif
--comment DYN-05 : le fuseau des rappels devient une surcharge facultative; à défaut, celui de l'établissement.
--
-- Depuis DYN-05, le fuseau est un paramètre de l'établissement (module plateforme, fuseauHoraire). Le
-- réglage des rappels portait le sien, en double : un établissement de Vancouver qui n'y touchait pas
-- recevait ses rappels à l'heure de l'Est. La colonne devient facultative : NULL signifie « le fuseau
-- de l'établissement », relu à chaque lecture.
--
-- Aucune ligne n'est réécrite. Un établissement qui avait enregistré un horaire a choisi son fuseau
-- dans le formulaire : le lui retirer changerait l'heure de ses rappels sans qu'il l'ait décidé. Sa
-- valeur reste donc une surcharge explicite, qu'il peut retirer en choisissant « celui de
-- l'établissement ».

alter table reglage_rappels alter column fuseau drop not null;

comment on column reglage_rappels.fuseau is 'Fuseau horaire IANA imposé aux rappels; NULL : celui de l''établissement (paramètre plateforme.fuseauHoraire).';
