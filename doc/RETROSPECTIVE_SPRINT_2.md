# OOGASalad Stand Up and Retrospective Discussion
### Bet308
### Brian Chen, Michael Setji, Ashley Ruan, Andrew Li, Michael Lei, Lydia Jung, Allen Yao, Carrie Hang


## Stand Up Meeting

### Michael lei

 * Created a proof of concept version of the project with entirely json defined games with a scratch like authoring environment to create/modify game jsons. 

 * Refactor the authoring environment to make it more user friendly


 * None


### Andrew Li

 * Created a proof of concept of a card game that is built upon smaller components that can be mixed and matched together. 

 * Refactor the code to reflect the agreed upon design. Create the authoring environment

 * The team has to make a decision on the design direction.
 

### Brian Chen

 * Work done this Sprint
* Implemented poker as a new game but reusing the same Card, Deck, Hand, etc. objects as well as using the same game engine and scene manager. However, we have decided against this design of having each game own an individual game rules file, and instead move over the game rules logic into JSON config files.
* Designed and implemented an AI player that can be used within multiplayer games like poker and UNO. Builds up context as the game progresses that captures every action and relevant game state that is fed to a LLM provided by Duke using an API key. The LLM will respond with the single best option it thinks is the most logical play. Makes multiplayer games fun even with only one user.

 * Plan for next Sprint?
	* Migrate the AI player logic into the new design we have.
* Create new variants of poker within the new design and refine the authoring environment.

 * Blockers/Issues in your way
 	* Need to understand the details of the new design we are going with

### Allen Yao

 * Work done this Sprint
  * Spent a long time working on a refactor of the existing project with working versions of UNO, poker, and blackjack in their own game-specific class definitions. Tried to build out an entity-component system while maintaining functionality. Componentized most of blackjack and much of poker and UNO. Used components to build a fusion game using the poker game and betting flow but a blackjack win condition without defining new classes. 
  * Built out betting with chips, including an exchange chips feature.

 * Plan for next Sprint?
  * Work on turning Michael L’s pseudocode-like design into a more component based structure, where components map to pseudocode in jsons. Use lessons learned from what I did this past week to make this happen. 

 * Blockers/Issues in your way
   * None
 

### Ashley Ruan
 * Work done this Sprint
implemented special card effects (draw card, skip turn) for UNO
added UNO deck definition + created config file for deck
added animations for UNO cards
debugged card matching issues

 * Plan for next Sprint?
integrate UNO into new set up to allow for authoring

 * Blockers/Issues in your way
need to figure out how we want to do authoring environment

### Lydia Jung

 * Work done this Sprint
Implemented the rules and how to play feature for any game in English/Spanish as long as the text file is uploaded
Spent a lot of it trying to abstract design choices in a way that allows the user to “create their own game” so that the game is made into its own json file. Tried to generalize the rules/setups/win conditions and make an environment where the user selects those nonnegotiable premises and builds a game from there.

 * Plan for next Sprint?
Integrate the new design ideas into the team’s new framework
Add more UI features 
Create multiplayer options

 * Blockers/Issues in your way
Still need to settle on a concrete, specific direction for the authoring environment
 

### Michael Setji

 * Work done this Sprint

Spent a majority of the time refactoring the design into an entity component system, though I ran into many issues with the implementation. 
Worked on fixes for blackjack splitting, doubling, and natural blackjack (though these became issues again after refactoring)

 * Plan for next Sprint?
develop a simple authoring environment for games given a certain structure so that the user can customize their poker, uno, or blackjack game into any variant they want. 

 * Blockers/Issues in your way
Need to plan out how to deal with authoring environment and creating robust rules within JSON files

### Carrie Hang

 * Work done this Sprint
designed UNO expression-based matching rule definition with Ashely
implemented game flow, turn manager, win condition and other game policies for UNO
implemented card and action apis for UNO

 * Plan for next Sprint?
integrate UNO into new set up to allow for authoring

 * Blockers/Issues in your way
need to figure out how we want to do authoring environment
 



## Project's current progress

We’ve created our big 3 card games (blackjack, poker, uno), and we’ve created several proof of concepts for options we can design towards in the future. 


## Current level of communication

Our current level of communication is good. We meet as a team 2x a week after each class, and additional times in smaller groups if needed. 


## Satisfaction with team roles

We are all satisfied with current team roles. 

## Teamwork that worked well

 * We split up into mini-groups to tackle each game, and we finished implementing them all. 

 * We met in person to discuss and finalize the design for the authoring environment. 


## Teamwork that could be improved

 * We can split up the work a bit more fairly. 

 * We can communicate what we’re doing and the directions we want to go earlier before building. 

## Teamwork to improve next Sprint

Next sprint we will be doing a big merge and refactor, so we plan to share more frequent updates on what everyone is doing. We also plan to practice pair programming more. 



