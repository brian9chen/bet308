# OOGASalad Stand Up and Retrospective Discussion
### Bet308
### Brian Chen, Michael Setji, Ashley Ruan, Andrew Li, Michael Lei, Lydia Jung, Allen Yao, Carrie Hang



## Stand Up Meeting

### Brian Chen

 * Work done this Sprint
	* Helped create the design plan for this project and initial brainstorming sessions for scope of our games and the authoring environment.
	* Planned out the basic structure of the repository to follow a model-view-controller architecture
	* Implemented the Card, Deck, Pile, Hand building blocks for the rest of the backend to use in their implementations.
	* Refactored game engine and scene manager to avoid dealing with specific game logic. Worked with Allen and Michael S. to wrap up Sprint 1 and build out a basic working version of Black Jack
 * Plan for next Sprint?
* Build out Poker functionality
* Design and implement Poker authoring environment
 * Blockers/Issues in your way
	* None


### Michael Lei

 * Work done this Sprint
	* created initial apis for GameRule and the implementation of BlackJackRule. 
* Created the data config object(BlackJackRuleConfig.java that encapsulates a BlackJackRule, ie what logic the rule uses to evaluate a hand, the shoe, etc
* Created a factory class to instantiate a BlackJackRule from a BlackJackRuleConfig object
 * Plan for next Sprint?
	* Create authoring environment for BlackJack
 * Blockers/Issues in your way
 	* 

### Allen Yao

 * Work done this Sprint
	* Built out a basic flow for launching the game. The main class now simply bootstraps components, the majority of work is done in SceneManager.
	* Refactored front end components and built out an initial splash screen. Text is all put into i18n files to support multiple languages
	* Worked with Michael S and Brian to build out a basic working version of blackjack using the standard 52 card deck. 

 * Plan for next Sprint?
	* work on creating an authoring environment where users can customize the various categories of games. 
	* work on building out the logic for poker

 * Blockers/Issues in your way
	* waiting on Brian to clean up some of the card / deck abstractions 
 

### Carrie Hang

 * Work done this Sprint
	* Developed GameEngine, which runs the execution-and-feedback loop of the card games
	* Developed StatePublisher and StateListener interfaces, which handle backend publishing of Game Table to frontend
	* Developed EventPublisher and EventListener interfaces, which handle more granular publishing of events that enable frontend view updates
	* Developed GameController, which bridges the backend (GameEngine) and frontend view classes

 * Plan for next Sprint?
* Design the authoring environments that allows user customization of their own card games	

 * Blockers/Issues in your way
	* Rule api refactoring
 

### Ashley Ruan

 * Work done this Sprint
	* Worked on loading rules and configuration from JSON file
	* Modified GameEngine to hold rules and table state
	* Created blackjack JSON file

 * Plan for next Sprint?
	* Figure out rules and deck abstractions and create authoring environment

 * Blockers/Issues in your way
	* Still need to figure out scope of customization to allow the users
 

### Andrew Li

 * Work done this Sprint
	* Worked with Brian on the project essentials in model/data
* Created the action panel and handled user actions in ActionHandler and ActionPanel

 * Plan for next Sprint?
	* Work on creating authoring environment
	* Work on adding in poker and uno

 * Blockers/Issues in your way
	* Waiting for major refactoring before starting Sprint 2
 

### Michael Setji

 * Work done this Sprint
	* Created the player model betting so that the player has its amount of money and it can be interacted with by the game
* Refactored action handlers to move away from god class
 * Plan for next Sprint?
	* Work on authoring environment for blackjack
	* Refactor so that game will easily extend into other games like poker and uno

 * Blockers/Issues in your way
	* current blackjack game is limited by the hand cycles so it is difficult to implement split
 

### Team Member 8

 * Work done this Sprint

 * Plan for next Sprint?

 * Blockers/Issues in your way

### Larry

 * Work done this Sprint
	* Refactored out redundancies in GameEngine and 
	* refactored payout and dealer policies into their own classes

 * Plan for next Sprint?
	* Work on creating authoring environment
	* Work on adding in poker and uno

 * Blockers/Issues in your way
	* No blockers
 



## Project's current progress


## Current level of communication
* Good, texting a lot, lots of meetings both as an entire team and among members individually

## Satisfaction with team roles

* We are all satisfied with our current team roles. Before each sprint, we all split up what we want to work on


## Teamwork that worked well

 * Two in person meetings per week has helped communication

 * Clarifying individual responsibilities has streamlined development


## Teamwork that could be improved

 * We could discuss design plans and keep up to date with each other’s changes better

 * We could summarize team meeting key points for people who aren’t able to make it


## Teamwork to improve next Sprint

* Next sprint we can work on reducing merge conflicts by better planning out when we work on each feature 
* Better understanding of individual roles now that the base foundation of our program is already created
 
