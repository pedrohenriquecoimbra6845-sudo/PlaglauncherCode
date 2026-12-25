from PIL import Image
# Original black-and-white skin for the welcome panel (front view, 16x32 pixels), drawn for Plag Launcher.
K=(17,17,17,255); D=(44,44,44,255); G=(122,122,122,255); L=(216,216,216,255); W=(250,250,250,255); M=(138,138,138,255); T=(0,0,0,0)
img=Image.new('RGBA',(16,32),T)
px=img.load()
def rect(x0,y0,x1,y1,c):
    for y in range(y0,y1+1):
        for x in range(x0,x1+1): px[x,y]=c
# head (x4..11, y0..7): light face, black hood-hair
rect(4,0,11,7,L)
rect(4,0,11,1,K)           # hair / hood top
rect(4,2,4,4,K); rect(11,2,11,4,K)   # side locks
rect(5,2,6,2,D); rect(9,2,10,2,D)    # fringe shadow
px[5,4]=W; px[6,4]=K; px[9,4]=K; px[10,4]=W   # eyes
rect(5,4,6,4,W); px[6,4]=K; px[5,4]=W
rect(9,4,10,4,W); px[9,4]=K; px[10,4]=W
rect(6,6,9,6,M)            # mouth
rect(4,7,11,7,K)           # collar line
# body (x4..11, y8..19): black hoodie with white details
rect(4,8,11,19,K)
rect(4,8,11,8,D)           # hood rim
rect(6,9,6,12,W); rect(9,9,9,12,W)   # drawstrings
for i in range(4):         # white diamond emblem (generic, not a brand mark)
    rect(7-i if i<2 else 5+(i-2),13+i,8+i if i<2 else 10-(i-2),13+i,W) if False else None
rect(7,14,8,17,W); rect(6,15,9,16,W); rect(7,15,8,16,K)
rect(4,18,11,19,D); rect(4,19,11,19,W)   # hem with a white line
# arms (x0..3 and x12..15, y8..19): black sleeves, white cuffs, light hands
for x0 in (0,12):
    rect(x0,8,x0+3,19,K)
    rect(x0,8,x0+3,9,D)
    rect(x0,16,x0+3,16,W)
    rect(x0,17,x0+3,19,L)
# legs (x4..7 and x8..11, y20..31): white trousers, grey shade, black shoes
rect(4,20,11,29,W)
rect(7,20,8,29,G)          # shade between the legs
rect(4,20,4,29,L); rect(11,20,11,29,L)
rect(4,30,7,31,K); rect(8,30,11,31,K)
rect(4,31,7,31,D); rect(8,31,11,31,D)
rect(7,20,8,20,D)
img.save('front_small.png')
big=img.resize((16*12,32*12),Image.NEAREST)
big.save('plag_welcome_skin.png',optimize=True)
bg=Image.new('RGBA',(300,420),(60,90,120,255)); bg.alpha_composite(big.resize((192,384),Image.NEAREST),(54,18)); bg.save('preview.png')
