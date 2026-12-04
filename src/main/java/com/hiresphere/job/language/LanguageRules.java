package com.hiresphere.job.language;

import com.hiresphere.job.language.LanguageFlag.Category;
import com.hiresphere.job.language.LanguageFlag.Severity;

import java.util.List;


final class LanguageRules {

    static final List<LanguageRule> ALL = List.of(

            LanguageRule.of("gender-only", Category.GENDER, Severity.HIGH,
                    "\\b(?:(?:male|female|men|women|boys|girls|gents|ladies)\\s+(?:(?:candidates?|applicants?)\\s+)?only"
                            + "|only\\s+(?:male|female|men|women|boys|girls|gents|ladies)(?:\\s+(?:candidates?|applicants?))?"
                            + "|(?:males?|females?)\\s+(?:candidates?\\s+)?(?:are\\s+)?(?:preferred|required))\\b",
                    "Limits the job to one gender.",
                    "Describe the work and the skills, not who should do it. Remove this unless the law allows it for this role."),

            LanguageRule.of("age-limit", Category.AGE, Severity.HIGH,
                    "\\b(?:age\\s*(?:limit|criteria|bar)\\b"
                            + "|age\\s+(?:below|under|above|over|between|upto|up\\s+to|not\\s+more\\s+than|should\\s+be|preferably)\\b"
                            + "|aged?\\s+(?:between\\s+)?\\d{2}\\b"
                            + "|(?:below|under|upto|up\\s+to|not\\s+more\\s+than|maximum|max)\\s+\\d{2}\\s*(?:years?|yrs?)\\s*(?:of\\s+age|old)\\b"
                            + "|\\d{2}\\s*(?:-|to)\\s*\\d{2}\\s*(?:years?|yrs?)\\s*(?:of\\s+age|old)\\b)",
                    "Sets an age requirement.",
                    "Remove it. Ask for the skills and experience the work needs."),

            LanguageRule.of("marital-status", Category.MARITAL_STATUS, Severity.HIGH,
                    "\\b(?:un-?married|single\\s+(?:candidates?|applicants?|only)|married\\s+(?:candidates?|applicants?|only)|marital\\s+status)\\b",
                    "Asks about or limits the job by marital status.",
                    "Remove it. Marital status says nothing about how well someone can do the work."),

            LanguageRule.of("appearance", Category.APPEARANCE, Severity.HIGH,
                    "\\b(?:good[-\\s]?looking|fair[-\\s]?complexion|height\\s+(?:and|&)\\s+weight)\\b",
                    "Asks for a particular look.",
                    "Remove it. Describe how the person needs to communicate, not how they look."),

            LanguageRule.of("appearance-soft", Category.APPEARANCE, Severity.MEDIUM,
                    "\\b(?:(?:attractive|pleasing|charming)\\s+(?:personality|appearance|looks)|presentable\\s+(?:looks|appearance))\\b",
                    "Often read as a requirement about looks.",
                    "Say what you need, for example 'clear and friendly communication with clients'."),

            LanguageRule.of("religion-caste", Category.RELIGION_CASTE, Severity.HIGH,
                    "\\b(?:(?:caste|religion|community)\\s+(?:preferred|only|required|should\\s+be)"
                            + "|(?:hindu|muslim|christian|sikh|buddhist|jain)\\s+(?:candidates?|applicants?)\\s+only)\\b",
                    "Limits the job by religion or caste.",
                    "Remove it. This has no place in a job post."),

            LanguageRule.of("disability-exclusion", Category.DISABILITY, Severity.HIGH,
                    "\\b(?:no\\s+disabilit(?:y|ies)|must\\s+not\\s+have\\s+(?:any\\s+)?(?:disabilit(?:y|ies)|health\\s+(?:issues?|problems?)))\\b",
                    "Excludes people with disabilities.",
                    "Remove it. State the real physical requirements of the job and say that reasonable adjustments are available."),

            LanguageRule.of("able-bodied", Category.DISABILITY, Severity.MEDIUM,
                    "\\b(?:able[-\\s]?bodied|physically\\s+fit|healthy\\s+(?:candidates?|individuals?))\\b",
                    "Can exclude people with disabilities.",
                    "State the actual physical requirements of the job instead."),

            LanguageRule.of("age-proxy", Category.AGE, Severity.MEDIUM,
                    "\\b(?:young\\s+(?:and\\s+)?(?:energetic|dynamic|candidates?|graduates?|professionals?|blood|people)"
                            + "|youthful|youngsters?|digital\\s+natives?|fresh\\s+blood)\\b",
                    "Reads as a preference for younger people.",
                    "Describe the skills and the ways of working you need."),

            LanguageRule.of("experience-cap", Category.AGE, Severity.MEDIUM,
                    "\\b(?:no\\s+more\\s+than|at\\s+most|maximum(?:\\s+of)?|max\\.?)\\s+\\d{1,2}\\s*(?:\\+\\s*)?(?:years?|yrs?)(?:\\s+of)?\\s+(?:work\\s+)?experience\\b",
                    "A maximum on experience can screen out older candidates.",
                    "Ask for a minimum, or describe the level of responsibility instead."),

            LanguageRule.of("energetic", Category.AGE, Severity.LOW,
                    "\\b(?:energetic|high[-\\s]energy)\\b",
                    "Often read as a preference for younger people.",
                    "Describe the pace or behaviour you need, for example 'comfortable in a fast-moving team'."),

            LanguageRule.of("native-speaker", Category.LANGUAGE_ORIGIN, Severity.MEDIUM,
                    "\\bnative(?:[-\\s]level)?\\s+(?:english\\s+|hindi\\s+)?speakers?\\b|\\bnative[-\\s]level\\s+(?:english|hindi)\\b",
                    "Excludes people who learned the language later, even when they are fluent.",
                    "Ask for the language level the job needs, for example 'fluent English'."),

            LanguageRule.of("culture-fit", Category.CULTURE_FIT, Severity.MEDIUM,
                    "\\b(?:culture(?:al)?\\s+fit|work\\s+hard,?\\s+play\\s+hard)\\b",
                    "Can favour people who are like the current team.",
                    "Describe the values or behaviours the team relies on."),

            LanguageRule.of("coded-title", Category.TONE, Severity.LOW,
                    "\\b(?:rock\\s?stars?|ninjas?|gurus?|wizards?)\\b",
                    "Vague, and can put off qualified people.",
                    "Say what the person will do and which skills you need."),

            LanguageRule.of("aggressive", Category.TONE, Severity.LOW,
                    "\\baggressive\\b(?!\\s+(?:targets?|goals?|growth|deadlines?|timelines?|schedules?|expansion))",
                    "Can read as a hostile or masculine-coded tone.",
                    "Use 'ambitious', or describe the target."),

            LanguageRule.of("gender-pair", Category.GENDER, Severity.LOW,
                    "\\b(?:he\\s*/\\s*she|she\\s*/\\s*he|his\\s*/\\s*her|her\\s*/\\s*his|him\\s*/\\s*her|her\\s*/\\s*him|s/he)\\b",
                    "Assumes two genders.",
                    "Write 'they' or 'you'."),

            LanguageRule.of("gender-pronoun", Category.GENDER, Severity.MEDIUM,
                    "\\b(?:he|his|him|himself|she|hers?|herself)\\b",
                    "Assumes the gender of the person you want to hire.",
                    "Write 'they' or 'you'."),

            LanguageRule.of("guys", Category.GENDER, Severity.LOW,
                    "\\bguys\\b",
                    "Addresses everyone as men.",
                    "Write 'team' or 'everyone'."),

            LanguageRule.of("gendered-term", Category.GENDER, Severity.LOW,
                    "\\b(?:salesmen|salesman|saleswoman|chairmen|chairman|businessmen|businessman|businesswoman|foreman"
                            + "|workmen|workman|fireman|policeman|craftsman|handyman|middleman|watchman|cameraman|repairman"
                            + "|tradesman|draftsman|spokesman|manpower|man[-\\s]hours?|stewardess|waitress|hostess)\\b",
                    "A job term that names a gender.",
                    "Use a neutral term such as salesperson, chair, workforce or staff hours."));

    private LanguageRules() {
    }
}