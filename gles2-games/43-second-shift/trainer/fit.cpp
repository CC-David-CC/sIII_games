// Stateless CPU worker. Reads a bounded stream of standardized transition rows,
// grouped by model. No file access, endpoints or simulator secrets needed.
#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <vector>
using namespace std;
constexpr int N=47,H=20,K=15,P=(N+1)*H+(H+1)*K;
using Model=array<float,P>;
struct Row {float x[N],y[K];};
static uint32_t state;
static unsigned bits(){state^=state<<13; state^=state>>17; state^=state<<5; return state;}

// Personalized vehicle rack and pedal curves. Estimate knots from each car's own
// observed speed errors and steering corrections, fit the output layer by ridge.
static Model car(const vector<Row>& data){
    Model w{};
    int n=0;
    for(int col:{44,45}){
        vector<float> magnitude;
        for(auto& r:data) magnitude.push_back(abs(r.x[col]));
        sort(magnitude.begin(),magnitude.end());
        float knot=magnitude[magnitude.size()*3/4];
        for(float k:{0.f,knot,col==44?.36f:.065f,col==44?.56f:.52f}){
            for(float sign:{1.f,-1.f}){
                int off=n++*(N+1);
                w[off]=-k;w[off+1+col]=sign;
                if(col==45)w[off+1+46]=-1;
            }
        }
    }
    w[16*(N+1)+1+46]=1;
    w[17*(N+1)]=1;w[17*(N+1)+1+46]=-1;
    // Fit steering and longitudinal controls separately, avoiding spurious
    // correlations such as steering left whenever the passenger asks to stop.
    for(int a=0;a<3;a++){
        int start=a?8:0,m=a?10:8;
        double g[10][11]={};
        for(auto& r:data){
            double h[11]={};
            for(int j=0;j<m;j++){
                const float* p=&w[(start+j)*(N+1)];
                h[j]=max(0.f,p[0]+p[45]*r.x[44]+p[46]*r.x[45]+p[47]*r.x[46]);
            }
            h[m]=r.y[a];
            for(int j=0;j<m;j++)for(int l=0;l<=m;l++)g[j][l]+=h[j]*h[l];
        }
        for(int j=0;j<m;j++)g[j][j]+=.001;
        for(int j=0;j<m;j++){
            double d=g[j][j];
            for(int l=0;l<=m;l++)g[j][l]/=d;
            for(int t=0;t<m;t++)if(t!=j){
                d=g[t][j];
                for(int l=0;l<=m;l++)g[t][l]-=d*g[j][l];
            }
        }
        for(int j=0;j<m;j++)w[(N+1)*H+a*(H+1)+start+j+1]=g[j][m];
    }
    return w;
}

// Mini-batch Adam, example order seeded identically for matched individual fits.
// One hidden layer. No identity or personality field in a row.
static Model person(vector<Row>& data){
    // Task feature selection based on the teacher contract. The observer still
    // logs its entire view, but e.g. a duty acknowledgement should never be
    // predicted from the incidental traffic or passenger count on a route.
    bool officer=data.front().x[41]>0, desk=data.front().x[42]>0;
    auto allowed=[&](int j){
        if(officer)return j==7||j==10||j==18;
        if(desk)return j==10||j==14;
        return j==10||j==14||j==0||j==7||j==8||j==9||j==17||j==18||j>=38;
    };
    for(auto& row:data)for(int j=0;j<N;j++)if(!allowed(j))row.x[j]=0;
    Model w{},mean{},variance{};
    state=617158;
    for(float& a:w)a=(int(bits()%2001)-1000)*.00018f;
    for(int i=0;i<H;i++)for(int j=0;j<N;j++)if(!allowed(j))w[i*(N+1)+1+j]=0;
    const int B=32,steps=1200;
    for(int t=0;t<steps;t++){
        Model grad{};
        for(int b=0;b<B;b++){
            const Row& r=data[bits()%data.size()];
            float h[H],out[K],delta[H]={};
            int q=0;
            for(float& v:h){
                v=w[q++];
                for(float x:r.x)v+=w[q++]*x;
                v=max(0.f,v);
            }
            for(float& a:out){
                a=w[q++];
                for(float v:h)a+=w[q++]*v;
            }
            float mx=*max_element(out,out+K),sum=0;
            for(float& a:out){a=expf(a-mx);sum+=a;}
            q=H*(N+1);
            for(int j=0;j<K;j++){
                float dy=out[j]/sum-r.y[j];
                grad[q++]+=dy;
                for(int k=0;k<H;k++){
                    delta[k]+=w[q]*dy;
                    grad[q++]+=h[k]*dy;
                }
            }
            q=0;
            for(int k=0;k<H;k++){
                if(h[k]<=0){q+=N+1;continue;}
                grad[q++]+=delta[k];
                for(float x:r.x)grad[q++]+=delta[k]*x;
            }
        }
        float rate=t<900?.008f:.0025f;
        for(int p=0;p<P;p++){
            float g=grad[p]/B;
            mean[p]=.9f*mean[p]+.1f*g;
            variance[p]=.99f*variance[p]+.01f*g*g;
            w[p]-=rate*mean[p]/(sqrtf(variance[p])+1e-7f);
        }
    }
    return w;
}
int main(){
    static_assert(sizeof(Row)==(N+K)*4,"unexpected row padding");
    uint32_t header[2];
    while(fread(header,4,2,stdin)==2){
        if(header[0]>=88||!header[1]||header[1]>200000)return 1;
        vector<Row> rows(header[1]);
        if(fread(rows.data(),sizeof(Row),rows.size(),stdin)!=rows.size())return 2;
        Model model=header[0]<64?person(rows):car(rows);
        if(fwrite(model.data(),4,P,stdout)!=P)return 3;
    }
}
